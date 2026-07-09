package com.example.ptmanageremployee.presentation.view

import com.example.ptmanageremployee.data.Network
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ptmanageremployee.data.Extras
import com.example.ptmanageremployee.data.shiftTimeRange
import com.example.ptmanageremployee.data.toUserMessage
import com.example.ptmanageremployee.domain.model.CreateSwapRequest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

class SubRequestActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val shiftId = intent.getLongExtra(Extras.SHIFT_ID, -1L)

        setPtmContent {
            val scope = rememberCoroutineScope()
            var dateLabel by remember { mutableStateOf("") }
            var timeLabel by remember { mutableStateOf("") }
            var targetAll by remember { mutableStateOf(true) }
            var reason by remember { mutableStateOf("") }
            var submitting by remember { mutableStateOf(false) }

            LaunchedEffect(shiftId) {
                if (shiftId <= 0) return@LaunchedEffect
                runCatching { Network.api.getShift(shiftId) }.getOrNull()?.let { shift ->
                    dateLabel = shift.workDate.orEmpty()
                    timeLabel = shiftTimeRange(shift.startTime, shift.endTime)
                }
            }

            PtmScreenScaffold(
                title = "대타요청",
                onBack = { finish() },
                bottomBar = {
                    PtmFloatingActionBar {
                        PtmPrimaryButton(
                            text = "대타요청 보내기",
                            loading = submitting,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                if (shiftId <= 0) {
                                    toast("대상 근무가 없습니다.")
                                    return@PtmPrimaryButton
                                }
                                val finalReason = reason.trim().ifBlank { "대타요청합니다." }
                                submitting = true
                                scope.launch {
                                    try {
                                        Network.api.createSwapRequest(CreateSwapRequest(shiftId, finalReason))
                                        toast("대타요청을 보냈어요")
                                        finish()
                                    } catch (cancelled: CancellationException) {
                                        throw cancelled
                                    } catch (e: Exception) {
                                        toast(e.toUserMessage())
                                        submitting = false
                                    }
                                }
                            },
                        )
                    }
                },
            ) { innerPadding ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .imePadding()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = PtmDimens.ScreenPadding, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    if (dateLabel.isNotBlank() || timeLabel.isNotBlank()) {
                        PtmCard(containerColor = PtmColors.BrandBg, borderColor = PtmColors.BrandBorder) {
                            Text("대상 근무", fontSize = 12.sp, color = PtmColors.Brand, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(4.dp))
                            Text(dateLabel, fontSize = 15.sp, color = PtmColors.TextSecondary)
                            Text(timeLabel, fontSize = 19.sp, fontWeight = FontWeight.Bold, color = PtmColors.TextPrimary)
                        }
                    }

                    PtmCard {
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            Text("요청 대상", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = PtmColors.TextSecondary)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                PtmFilterChip("전체 직원", targetAll, onClick = { targetAll = true })
                                PtmFilterChip("직접 선택", !targetAll, onClick = { targetAll = false })
                            }
                            PtmTextField(
                                value = reason,
                                onValueChange = { reason = it },
                                label = "사유",
                                placeholder = "대타가 필요한 이유를 입력해 주세요",
                                singleLine = false,
                                minLines = 4,
                            )
                        }
                    }
                }
            }
        }
    }
}
