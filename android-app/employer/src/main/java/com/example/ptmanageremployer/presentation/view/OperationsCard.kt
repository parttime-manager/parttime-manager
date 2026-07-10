package com.example.ptmanageremployer.presentation.view

import com.example.ptmanageremployer.domain.repository.AppDeps
import com.example.ptmanageremployer.domain.*
import androidx.core.content.edit
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.ptmanageremployer.domain.model.*
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.CancellationException

@Composable
private fun rememberNumberSetting(key: String, initial: String = ""): MutableState<String> {
    val prefs = LocalContext.current.getSharedPreferences("labor_budget", 0)
    return remember(key) { mutableStateOf(prefs.getString(key, initial).orEmpty()) }
}

@Composable
private fun numberSetting(
    label: String,
    key: String,
    limit: Int,
    initial: String = "",
    input: MutableState<String> = rememberNumberSetting(key, initial),
): Long? {
    val prefs = LocalContext.current.getSharedPreferences("labor_budget", 0)
    PtmTextField(input.value, { value ->
        if (value.length <= limit && value.all { it in '0'..'9' }) {
            input.value = value
            prefs.edit { putString(key, value) }
        }
    }, label, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
    return input.value.toLongOrNull()
}

@Composable
internal fun OperationsCard(report: PayrollSummary, month: YearMonth, tab: Int, selectTab: (Int) -> Unit) {
    val store = report.workplaceId ?: return
    val prefix = "${AppDeps.session.userId}.$store"
    PtmCard {
        PtmSectionHeader("매장 운영 분석")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("매출 기반 인원 추천", "근무 형평성", "요금제").forEachIndexed { index, title ->
                PtmFilterChip(title, selected = tab == index, onClick = {
                    selectTab(if (tab == index) -1 else index)
                }, modifier = Modifier.semantics { selected = tab == index })
            }
        }
    }
    if (tab < 0) return
    if (tab == 2) {
        PtmCard {
            Text("월 구독료 비교 · 실제 결제 없음")
            Text("Free   무료 · 편성, 출퇴근, 대타")
            Text("Standard   9,900원 · 예산과 매출 분석 추가")
            Text("Pro   19,900원 · 인력 추천과 형평성 분석 추가")
            val saved = numberSetting("월 관리 시간 절감 가치(원)", "$prefix.value", 12)
            if (saved != null) Text("월 순절감액\nStandard  ${won(saved - 9900)}\nPro  ${won(saved - 19900)}")
        }
        return
    }
    var shifts by remember(tab) { mutableStateOf<List<ShiftDto>?>(null) }
    var swaps by remember(tab) { mutableStateOf<List<SwapRequestDto>?>(null) }
    var failed by remember { mutableStateOf(false) }
    var reload by remember { mutableIntStateOf(0) }
    val resume = rememberResumeCounter()
    LaunchedEffect(resume, tab, reload) {
        failed = false
        try {
            val rows = AppDeps.shifts.getShifts(
                workplaceId = store, from = month.atDay(1).minusDays(1).toString(),
                to = month.atEndOfMonth().toString(),
            )
            if (tab == 1) {
                val ids = rows.filter { it.workDate?.startsWith(month.toString()) == true }.map { it.id }.toSet()
                swaps = AppDeps.swaps.getSwapRequests(store, "all").filter { it.shiftId in ids }
            }
            shifts = rows.filter { it.workDate != null && it.startTime != null && it.endTime != null && it.attendanceStatus != "ABSENT" }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            failed = true
        }
    }
    val rows = shifts
    if (failed || rows == null) {
        PtmCard {
            Text(if (failed) "편성 내역을 불러오지 못했어요." else "편성 내역을 불러오는 중…")
            if (failed) TextButton(onClick = { reload++ }) { Text("다시 불러오기") }
        }
        return
    }
    if (tab == 0) {
        Staffing(report, month, prefix, rows)
    } else {
        PtmCard {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                PtmSectionHeader("근무 형평성")
                Text("초안 포함 · 결근 제외 · 입력값은 이 기기에 자동 저장")
                val closing = numberSetting("마감 기준 시각(0~23시)", "$prefix.close", 2, "22")?.toInt()
                if (closing == null || closing > 23) {
                    Text("0~23시를 입력하세요.")
                    return@Column
                }
                Text("근무 시작일 기준 · 변경은 기록 도입 후 남아 있는 근무만 집계")
                val current = rows.filter { it.workDate!!.startsWith(month.toString()) }
                Text("발행 후 편성 변경 ${current.sumOf { it.scheduleChanges }}회")
                report.items.forEach { person ->
                    val id = person.employeeId ?: return@forEach
                    val own = current.filter { it.employeeId == id }
                    val dates = own.map { LocalDate.parse(it.workDate) }
                    val hours = own.sumOf { shiftHours(it.startTime, it.endTime) }
                    val late = own.count {
                        val end = LocalTime.parse(it.endTime)
                        end.hour >= closing || end < LocalTime.parse(it.startTime)
                    }
                    val requests = swaps.orEmpty().count { it.requesterId == id }
                    val accepted = swaps.orEmpty().count { it.substituteId == id && it.status == "APPROVED" }
                    Text("${person.employeeName} · ${hoursLabel(hours)} · 총 ${own.size}회")
                    val weekends = dates.count { it.dayOfWeek.value >= 6 }
                    val share = if (own.isEmpty()) "—" else "%.0f%%".format(100.0 * weekends / own.size)
                    Text("주말 ${weekends}회($share) · 마감 ${late}회 · 최장 연속 ${longestRun(dates)}일\n대타 요청 ${requests}회 · 대신 근무 승인 ${accepted}회")
                    val wanted = numberSetting("월 희망 근무시간", "$prefix.$month.wanted.$id", 3)
                    if (wanted != null && wanted > 0) Text("희망 대비 편성 %.1f%%".format(hours * 100 / wanted))
                }
            }
        }
    }
}

@Composable
private fun Staffing(report: PayrollSummary, month: YearMonth, prefix: String, shifts: List<ShiftDto>) {
    val now = LocalDateTime.now(ZoneId.of("Asia/Seoul"))
    val today = now.toLocalDate()
    val context = LocalContext.current
    val prefs = context.getSharedPreferences("labor_budget", 0)
    var date by remember(month) { mutableStateOf(if (YearMonth.from(today) == month) today else month.atDay(1)) }
    var hour by remember(prefix) {
        mutableIntStateOf(prefs.getString("$prefix.hour", null)?.toIntOrNull()?.takeIf { it in 0..23 } ?: 12)
    }
    var showHours by remember { mutableStateOf(false) }
    var showBasis by remember { mutableStateOf(false) }
    var showDetails by remember { mutableStateOf(false) }

    val minimumKey = "$prefix.min.$hour"
    val demandKey = "$prefix.$date.$hour.forecast"
    val capacityKey = "$prefix.capacity"
    val minimum = rememberNumberSetting(minimumKey)
    val demand = rememberNumberSetting(demandKey)
    val capacity = rememberNumberSetting(capacityKey)
    fun number(key: String) = prefs.getString("$prefix.$key", null)?.toLongOrNull()
    fun historyAt(hour: Int) = (1L..4L).mapNotNull { week -> number("${date.minusWeeks(week)}.$hour.actual") }

    val history = historyAt(hour)
    val forecast = history.takeIf { it.isNotEmpty() }?.let { it.sum() / it.size }
    val demandValue = demand.value.toLongOrNull()
    val capacityValue = capacity.value.toLongOrNull()
    val expected = demandValue ?: forecast
    val scheduled = shifts.count { it.covers(date, hour) }
    val required = recommendedStaff(minimum.value.toLongOrNull(), expected, capacityValue)
    val basis = when {
        required == null -> "최소 인원을 입력하거나 예상 매출과 1인당 목표 매출을 설정하세요."
        expected == null -> "예상 매출 자료가 없어 최소 인원을 적용했어요."
        capacityValue == null || capacityValue == 0L -> "1인당 목표 매출이 없어 최소 인원을 적용했어요."
        demandValue != null -> "직접 입력한 예상 매출 ${won(demandValue)} 적용"
        else -> "최근 4주 같은 요일·시간 평균 ${won(expected)} 적용 (${history.size}건)"
    }

    PtmCard {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            PtmSectionHeader("시간대별 인원 추천")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PtmOutlineButton(date.format(StaffingDateFormat) + " ▾", onClick = {
                    android.app.DatePickerDialog(context, { _, year, selectedMonth, day ->
                        date = LocalDate.of(year, selectedMonth + 1, day)
                    }, date.year, date.monthValue - 1, date.dayOfMonth).apply {
                        val zone = ZoneId.systemDefault()
                        datePicker.minDate = month.atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()
                        datePicker.maxDate = month.atEndOfMonth().atStartOfDay(zone).toInstant().toEpochMilli()
                    }.show()
                })
                Box {
                    PtmOutlineButton("${hour}시 ▾", onClick = { showHours = true })
                    DropdownMenu(expanded = showHours, onDismissRequest = { showHours = false }) {
                        for (option in 0..23) {
                            DropdownMenuItem(
                                text = { Text("${option}시") },
                                onClick = {
                                    hour = option
                                    prefs.edit { putString("$prefix.hour", option.toString()) }
                                    showHours = false
                                },
                                modifier = Modifier.semantics { selected = hour == option },
                            )
                        }
                    }
                }
            }
            StaffingSummary(scheduled, required, basis)
            HorizontalDivider(color = PtmColors.Divider)
            PtmMenuRow(if (showBasis) "추천 기준 접기" else "추천 기준 설정") { showBasis = !showBasis }
            if (showBasis) {
                numberSetting("최소 인원 · 매일 ${hour}시 (명)", minimumKey, 3, input = minimum)
                numberSetting("예상 매출 · 선택 시간대 (원)", demandKey, 12, input = demand)
                numberSetting("1인당 시간당 목표 매출 (원)", capacityKey, 12, input = capacity)
                Text(
                    "예상 매출을 비우면 최근 4주 평균을 사용합니다. 예상 매출을 1인당 목표로 나눈 뒤 올림하고, 최소 인원과 비교해 큰 값을 권장합니다. 입력값은 이 기기에 자동 저장됩니다.",
                    fontSize = 13.sp, color = PtmColors.TextSecondary,
                )
            }
        }
    }

    var availability by remember { mutableStateOf<Map<Long, Map<String, String>>?>(null) }
    var failed by remember { mutableStateOf(false) }
    var reload by remember { mutableIntStateOf(0) }
    LaunchedEffect(reload, rememberResumeCounter()) {
        failed = false
        try {
            availability = AppDeps.payroll.plan(report.workplaceId!!, month.toString()).availability
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            failed = true
        }
    }

    PtmCard {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            PtmSectionHeader("하루 편성 추천")
            Text("기존 근무와 겹치지 않는 직원 중 월 편성 시간이 적은 순이에요. 근무표에는 직접 반영하세요.",
                fontSize = 13.sp, color = PtmColors.TextSecondary)
            val available = availability
            if (failed || available == null) {
                Text(if (failed) "직원 가능 시간을 불러오지 못했어요." else "직원 가능 시간을 불러오는 중…")
            } else {
                val targets = buildMap {
                    for (h in 0..23) {
                        val salesHistory = historyAt(h)
                        val estimated = number("$date.$h.forecast")
                            ?: salesHistory.takeIf { it.isNotEmpty() }?.let { it.sum() / it.size }
                        recommendedStaff(number("min.$h"), estimated, capacityValue)?.let { put(h, it) }
                    }
                }
                val proposals = roster(date, shifts, report.items, available, targets)
                when {
                    targets.isEmpty() -> Text("추천 기준을 설정하면 시간대별 후보를 확인할 수 있어요.")
                    proposals.isEmpty() -> Text("기준을 설정한 ${targets.size}개 시간대의 편성이 적정해요.")
                    else -> Text("기준 설정 ${targets.size}개 시간대", fontSize = 13.sp, color = PtmColors.TextSecondary)
                }
                proposals.forEach { (h, gap, names) ->
                    HorizontalDivider(color = PtmColors.Divider)
                    Text("${h}시 · " + if (gap > 0) "${gap}명 부족" else "${-gap}명 여유",
                        fontWeight = FontWeight.Bold, color = if (gap > 0) PtmColors.WarnOrange else PtmColors.Brand)
                    if (gap > 0) Text(if (names.isEmpty()) "편성 가능한 직원이 없어요." else names.joinToString(" · "))
                }
                val ranges = report.items.mapNotNull { person ->
                    available[person.employeeId]?.get(date.toString())?.let { "${person.employeeName} ${it.replace("-", "시~")}시" }
                }
                HorizontalDivider(color = PtmColors.Divider)
                Text("제출된 가능 시간", fontWeight = FontWeight.Bold)
                Text(if (ranges.isEmpty()) "제출한 직원이 없어요." else ranges.joinToString("\n"))
            }
            if (available != null || failed) {
                TextButton(onClick = { reload++ }) { Text(if (failed) "다시 불러오기" else "가능 시간 새로고침") }
            }
        }
    }

    PtmCard {
        PtmMenuRow(
            if (showDetails) "매출 실적·비용 비교 접기" else "매출 실적·비용 비교",
            subtitle = "일 매출, 시간대 실적, 인건비 시뮬레이션",
        ) { showDetails = !showDetails }
        if (showDetails) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                val sales = numberSetting("일 매출 (원) · 월 누적과 별도", "$prefix.$date.sales", 12)
                val actual = report.daily?.find { it.date == date.toString() }
                if (actual == null) Text("선택일에 출퇴근 완료 기록이 없어요.")
                else {
                    PtmInfoRow("완료 인건비 · 근무 시간", "${won(actual.amount)} · ${actual.minutes}분")
                    if (sales != null && sales > 0) {
                        PtmInfoRow("인건비율", "%.1f%%".format(actual.amount * 100.0 / sales))
                        if (actual.minutes > 0) PtmInfoRow("근무 시간당 매출", won(sales * 60 / actual.minutes))
                    }
                }
                if (date.atTime(hour, 0).plusHours(1) <= now) {
                    val measured = numberSetting("${hour}시 실제 매출 (원)", "$prefix.$date.$hour.actual", 12)
                    if (measured != null && expected != null) {
                        PtmInfoRow("예측 대비 매출 차이", won(measured - expected))
                        if (forecast != null) PtmInfoRow("4주 평균 대비 절대 오차", won(kotlin.math.abs(measured - forecast)))
                    }
                }
                HorizontalDivider(color = PtmColors.Divider)
                PtmSectionHeader("한 시간 인건비 비교")
                val wage = numberSetting("가정 평균 시급 (원)", "$prefix.scenarioWage", 8)
                val count = numberSetting("변경 후 인원 (명)", "$prefix.scenarioCount", 3)
                val percent = numberSetting("목표 인건비율 (1~100%)", "$prefix.scenarioPercent", 3)?.toInt()
                if (wage != null && count != null) {
                    val cost = wage * count
                    PtmInfoRow("현재 → 변경 후", "${won(wage * scheduled)} → ${won(cost)}")
                    PtmInfoRow("인건비 차이", won(cost - wage * scheduled))
                    if (percent != null && percent in 1..100) {
                        PtmInfoRow("목표 비율에 필요한 매출", "${won(requiredSales(cost, percent))} 이상")
                    } else {
                        Text("목표 인건비율을 1~100 사이로 입력하세요.")
                    }
                }
            }
        }
    }
}

private val StaffingDateFormat = DateTimeFormatter.ofPattern("M월 d일 (EEE)", Locale.KOREAN)

@Composable
internal fun StaffingSummary(scheduled: Int, required: Long?, basis: String) {
    PtmCard(
        containerColor = PtmColors.BrandLight,
        borderColor = PtmColors.BrandBorder,
        contentPadding = PaddingValues(16.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            val gap = required?.minus(scheduled)
            val status = when {
                gap == null -> "추천 기준 미설정"
                gap > 0 -> "${gap}명 부족"
                gap < 0 -> "${-gap}명 여유"
                else -> "편성 적정"
            }
            Text(status, fontWeight = FontWeight.Bold, fontSize = 19.sp,
                color = if (gap != null && gap > 0) PtmColors.WarnOrange else PtmColors.Brand)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.Start) {
                    Text("현재 편성", fontSize = 13.sp, color = PtmColors.TextSecondary)
                    Text("${scheduled}명", fontSize = 22.sp, fontWeight = FontWeight.Bold)
                }
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.Start) {
                    Text("권장 인원", fontSize = 13.sp, color = PtmColors.TextSecondary)
                    Text(required?.let { "${it}명" } ?: "—", fontSize = 22.sp, fontWeight = FontWeight.Bold)
                }
            }
            Text(basis, fontSize = 13.sp, color = PtmColors.TextSecondary)
            Text("정각 기준 · 초안 포함 · 결근 제외", fontSize = 12.sp, color = PtmColors.TextTertiary)
        }
    }
}
