package com.example.ptmanageremployer.presentation.view

import com.example.ptmanageremployer.domain.repository.AppDeps
import com.example.ptmanageremployer.domain.*
import androidx.core.content.edit
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.example.ptmanageremployer.domain.model.*
import java.time.*
import kotlinx.coroutines.*

@Composable
internal fun PlanTools(report: PayrollSummary, month: YearMonth, refresh: () -> Unit) {
    val context = LocalContext.current
    val store = report.workplaceId ?: return
    val prefix = "${AppDeps.session.userId}.$store."
    val prefs = remember { context.getSharedPreferences("labor_budget", 0) }
    val revision = "$prefix$month.revision"
    fun local() = prefs.all.mapNotNull { (key, value) ->
        if (value !is String || value.isEmpty()) return@mapNotNull null
        when {
            key == "$prefix$month.sales" || key == "$prefix$month.budget" -> key.substringAfterLast('.') to value
            key.startsWith("$prefix$month-") -> key.removePrefix(prefix) to value
            else -> null
        }
    }.toMap()
    fun fullKey(key: String) = if (key == "sales" || key == "budget") "$prefix$month.$key" else prefix + key
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var pending by remember { mutableStateOf<PlanView?>(null) }
    var csv by remember { mutableStateOf<Map<String, String>?>(null) }
    fun runTask(action: suspend () -> String) {
        busy = true
        scope.launch {
            try {
                message = action()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                message = when {
                    e.isConflict() -> "서버에 새 버전이 있습니다. 기기 자료를 확인한 뒤 불러오세요."
                    e is IllegalArgumentException -> e.message ?: "파일 형식을 확인하세요."
                    else -> "작업 실패 · ${e.toUserMessage()}"
                }
            } finally {
                busy = false
            }
        }
    }
    val resolver = context.contentResolver
    val picker = rememberLauncherForActivityResult(OpenDocument()) { uri ->
        if (uri != null) runTask {
            csv = withContext(Dispatchers.IO) {
                checkNotNull(resolver.openInputStream(uri)).use { readSales(it, month, LocalDateTime.now(ZoneId.of("Asia/Seoul"))) }
            }
            "CSV 검증 완료"
        }
    }
    val exporter = rememberLauncherForActivityResult(CreateDocument("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")) { uri ->
        if (uri != null) runTask {
            val shifts = AppDeps.shifts.getShifts(workplaceId = store, from = month.atDay(1).toString(), to = month.atEndOfMonth().toString())
            val latest = AppDeps.payroll.getPayroll(store, month.toString())
            val values = local()
            withContext(Dispatchers.IO) {
                checkNotNull(resolver.openOutputStream(uri, "wt")).use { EmployerDeps.workbookExporter.export(it, latest, shifts, values) }
            }
            "엑셀 저장 완료"
        }
    }
    PtmCard(Modifier.fillMaxWidth()) {
        PtmSectionHeader("$month 운영 자료")
        Text("월 예산·누적 매출·일 매출·시간대 실적과 예측만 서버에 저장합니다. 입력 후 직접 저장하세요.")
        Row {
            TextButton(enabled = !busy, onClick = {
                runTask {
                    val saved = AppDeps.payroll.savePlan(store, month.toString(), PlanInput(prefs.getLong(revision, 0), local()))
                    prefs.edit { putLong(revision, saved.revision) }
                    "서버 저장 완료 · ${saved.entries.size}건"
                }
            }) { Text("서버 저장") }
            TextButton(enabled = !busy, onClick = {
                runTask {
                    val plan = AppDeps.payroll.plan(store, month.toString())
                    if (plan.revision == 0L) "저장된 자료가 없습니다." else {
                        pending = plan
                        "서버 조회 완료"
                    }
                }
            }) { Text("불러오기") }
        }
        Text("CSV · date,hour,sales (UTF-8, 64KB 이하)\n예시  ${month.atDay(1)},9,120000\n엑셀에 이름과 급여가 포함됩니다. 개인 저장소를 선택하세요.")
        Row {
            TextButton(enabled = !busy, onClick = { picker.launch(arrayOf("text/*", "application/vnd.ms-excel")) }) { Text("매출 CSV 가져오기") }
            TextButton(enabled = !busy, onClick = { exporter.launch("PTManager-$store-$month.xlsx") }) { Text("엑셀 저장") }
        }
        if (busy || message.isNotEmpty()) Text(if (busy) "처리 중…" else message)
    }
    val server = pending
    val values = server?.entries ?: csv ?: return
    fun dismiss() { pending = null; csv = null }
    AlertDialog(onDismissRequest = ::dismiss, title = { Text("$month 자료 반영") },
        text = { Text(if (server != null) "기기의 해당 월 예산과 매출 자료 ${local().size}건을 서버 자료 ${values.size}건으로 교체합니다. 저장하지 않은 값이 사라집니다."
            else "시간대 매출 ${values.size}건 중 기존 ${values.keys.count { prefs.contains(fullKey(it)) }}건을 덮어씁니다. 일·월 합계는 그대로 유지됩니다.") },
        confirmButton = {
            TextButton(onClick = {
                prefs.edit {
                    if (server != null) {
                        local().keys.forEach { remove(fullKey(it)) }
                        putLong(revision, server.revision)
                    }
                    values.forEach { (key, value) -> putString(fullKey(key), value) }
                }
                dismiss()
                refresh()
                message = "기기 반영 완료 · ${values.size}건"
            }) { Text("반영") }
        }, dismissButton = { TextButton(onClick = ::dismiss) { Text("취소") } })
}
