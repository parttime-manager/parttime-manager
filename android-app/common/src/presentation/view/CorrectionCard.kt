package com.example.ptmanagercommon.presentation.view

import com.example.ptmanagercommon.domain.repository.AppDeps
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.ptmanagercommon.domain.model.CorrectionRequest
import com.example.ptmanagercommon.domain.model.ShiftDto
import com.example.ptmanagercommon.presentation.viewmodel.CorrectionViewModel
import java.time.*
import java.time.format.DateTimeFormatter

private val seoul = ZoneId.of("Asia/Seoul")
private val stamp = DateTimeFormatter.ofPattern("MM/dd HH:mm").withZone(seoul)
private fun label(value: String?) = value?.let { stamp.format(Instant.parse(it)) } ?: "누락"

@Composable
fun CorrectionCard(shift: ShiftDto, model: CorrectionViewModel, employer: Boolean) {
    if (!shift.published || (!employer && shift.employeeId != AppDeps.session.userId)) return
    val day = LocalDate.parse(shift.workDate ?: return)
    val start = LocalTime.parse(shift.startTime ?: return)
    val end = LocalTime.parse(shift.endTime ?: return)
    val finish = day.atTime(end).plusDays(if (end <= start) 1 else 0)
    if (finish.isAfter(LocalDateTime.now(seoul))) return

    LaunchedEffect(shift.id) { model.load(shift.id) }
    val history = model.history
    val missing = shift.checkedInAt == null || shift.checkedOutAt == null
    if (!missing && history?.isEmpty() == true) return
    PtmCard {
        Text("근태 정정 · 한국 시간", color = PtmColors.TextPrimary)
        model.error?.let {
            Text(it, color = PtmColors.TextSecondary)
            TextButton(onClick = { model.load(shift.id) }) { Text("다시 불러오기") }
        }
        if (history == null) return@PtmCard
        for (entry in history) {
            Spacer(Modifier.height(12.dp))
            Text("기존  ${label(entry.previousIn)} ~ ${label(entry.previousOut)}")
            Text("요청  ${label(entry.requestedIn)} ~ ${label(entry.requestedOut)}")
            Text(entry.reason)
            val status = when (entry.approved) { true -> "승인"; false -> "거절"; null -> "처리 대기" }
            Text(status + (entry.decidedAt?.let { " · ${label(it)}" } ?: ""), color = PtmColors.Brand)
            if (employer && entry.approved == null) {
                Row {
                    TextButton(enabled = !model.busy, onClick = { model.decide(shift.id, entry.id, false) }) { Text("거절") }
                    TextButton(enabled = !model.busy, onClick = { model.decide(shift.id, entry.id, true) }) { Text("승인") }
                }
            }
        }
        if (!employer && missing && history.all { it.approved == false }) {
            var from by rememberSaveable { mutableStateOf("") }
            var to by rememberSaveable { mutableStateOf("") }
            var reason by rememberSaveable { mutableStateOf("") }
            PtmInfoRow("기록", "${label(shift.checkedInAt)} ~ ${label(shift.checkedOutAt)}")
            Text("퇴근이 출근보다 이르면 다음 날로 계산합니다.")
            PtmTextField(from, { from = it }, "출근 (HH:mm)")
            PtmTextField(to, { to = it }, "퇴근 (HH:mm)")
            PtmTextField(reason, { reason = it.take(300) }, "정정 사유")
            val time = Regex("([01][0-9]|2[0-3]):[0-5][0-9]")
            PtmPrimaryButton(
                text = "정정 요청",
                onClick = { model.request(shift.id, CorrectionRequest(from, to, reason)) },
                enabled = time.matches(from) && time.matches(to) && from != to && reason.isNotBlank(),
                loading = model.busy,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
