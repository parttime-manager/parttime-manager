package com.example.ptmanageremployee.presentation.view

import com.example.ptmanageremployee.domain.repository.AppDeps
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.ptmanageremployee.domain.model.*
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
internal fun AvailabilityCard(date: LocalDate, store: Long) = key(date, store) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val month = YearMonth.from(date).toString()
    val day = date.toString()
    var plan by remember { mutableStateOf<PlanView?>(null) }
    var busy by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf(false) }
    var start by remember { mutableStateOf("") }
    var end by remember { mutableStateOf("") }

    fun request(input: PlanInput? = null) {
        busy = true
        scope.launch {
            try {
                plan = if (input == null) AppDeps.payroll.plan(store, month) else AppDeps.payroll.savePlan(store, month, input)
                if (input != null) context.toast("가능 시간을 반영했습니다.")
                editing = false
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                context.toast(e.toUserMessage())
            } finally {
                busy = false
            }
        }
    }
    LaunchedEffect(Unit) { request() }
    val current = plan
    val slot = current?.entries?.get(day)
    PtmCard {
        Text("$day 근무 가능 시간 · " + when {
            busy -> "처리 중…"
            current == null -> "조회 실패"
            slot == null -> "미제출"
            else -> slot.replace("-", "시 ~ ") + "시"
        })
        if (editing && current != null) {
            val keyboard = KeyboardOptions(keyboardType = KeyboardType.Number)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PtmTextField(start, { start = it.take(2).filter(Char::isDigit) }, "시작(0~23시)", Modifier.weight(1f), keyboardOptions = keyboard)
                PtmTextField(end, { end = it.take(2).filter(Char::isDigit) }, "종료(1~24시)", Modifier.weight(1f), keyboardOptions = keyboard)
            }
            val from = start.toIntOrNull() ?: -1
            val to = end.toIntOrNull() ?: -1
            Text("하루 한 구간을 사장에게 공유합니다. 자정을 넘으면 다음 날에 나누어 제출하세요.")
            Row {
                TextButton(enabled = !busy && from in 0..23 && to in (from + 1)..24, onClick = {
                    request(PlanInput(current.revision, current.entries + (day to "$from-$to")))
                }) { Text("제출") }
                if (slot != null) TextButton(enabled = !busy, onClick = {
                    request(PlanInput(current.revision, current.entries - day))
                }) { Text("철회") }
                TextButton(enabled = !busy, onClick = { request() }) { Text("취소·새로고침") }
            }
        } else if (!busy) {
            TextButton(onClick = {
                if (current == null) request() else {
                    start = slot?.substringBefore('-').orEmpty()
                    end = slot?.substringAfter('-').orEmpty()
                    editing = true
                }
            }) { Text(if (current == null) "다시 시도" else "가능 시간 입력") }
        }
    }
}
