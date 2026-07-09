package com.example.ptmanageremployer.presentation.view

import com.example.ptmanageremployer.data.Network
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ptmanageremployer.data.TokenStore
import com.example.ptmanageremployer.data.attendanceLabel
import com.example.ptmanageremployer.data.dateTimeLabel
import com.example.ptmanageremployer.data.shiftTimeRange
import com.example.ptmanageremployer.data.toUserMessage
import com.example.ptmanageremployer.domain.model.ShiftDto
import kotlinx.coroutines.CancellationException
import java.time.LocalDate

class ShiftAttendanceActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val today = LocalDate.now().toString()

        setPtmContent {
            var shifts by remember { mutableStateOf<List<ShiftDto>>(emptyList()) }
            var loaded by remember { mutableStateOf(false) }

            LaunchedEffect(Unit) {
                val workplaceId = TokenStore.workplaceId
                if (workplaceId <= 0) {
                    loaded = true
                    return@LaunchedEffect
                }
                try {
                    shifts = Network.api.getShifts(workplaceId = workplaceId, from = today, to = today)
                    loaded = true
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (e: Exception) {
                    toast(e.toUserMessage())
                    loaded = true
                }
            }

            PtmScreenScaffold(
                title = "오늘 출근 현황",
                onBack = { finish() },
            ) { innerPadding ->
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentPadding = PaddingValues(
                        horizontal = PtmDimens.ScreenPadding,
                        vertical = 16.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item {
                        Text(
                            text = "$today · 우리 매장",
                            fontSize = 14.sp,
                            color = PtmColors.TextTertiary,
                        )
                        Spacer(Modifier.height(10.dp))
                        PtmCard {
                            Row(modifier = Modifier.fillMaxWidth()) {
                                PtmStatColumn("출근", shifts.count { it.attendanceStatus == "PRESENT" }.toString())
                                PtmStatColumn("지각", shifts.count { it.attendanceStatus == "LATE" }.toString())
                                PtmStatColumn("결근", shifts.count { it.attendanceStatus == "ABSENT" }.toString())
                            }
                        }
                    }

                    if (loaded && shifts.isEmpty()) {
                        item { PtmEmptyState("오늘 예정된 근무가 없습니다.") }
                    } else {
                        items(shifts, key = { it.id }) { shift ->
                            val (bg, fg) = when (shift.attendanceStatus) {
                                "PRESENT" -> PtmColors.AccentGreenBg to PtmColors.AccentGreen
                                "LATE" -> PtmColors.WarnBg to PtmColors.WarnOrange
                                "ABSENT" -> PtmColors.AccentRedBg to PtmColors.AccentRed
                                else -> PtmColors.BrandChip to PtmColors.Brand
                            }
                            val checkedIn = shift.checkedInAt?.let { "출근 ${dateTimeLabel(it)}" } ?: "출근 기록 없음"
                            PtmCard(contentPadding = PaddingValues(18.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = shift.employeeName ?: "직원 #${shift.employeeId}",
                                            fontSize = 15.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = PtmColors.TextPrimary,
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = "${shiftTimeRange(shift.startTime, shift.endTime)} · $checkedIn",
                                            fontSize = 13.sp,
                                            color = PtmColors.TextTertiary,
                                        )
                                    }
                                    PtmBadge(attendanceLabel(shift.attendanceStatus), bg, fg)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
