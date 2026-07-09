package com.example.ptmanageremployee.presentation.view

import com.example.ptmanageremployee.data.Network
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ptmanageremployee.data.Extras
import com.example.ptmanageremployee.data.TokenStore
import com.example.ptmanageremployee.data.shiftTimeRange
import com.example.ptmanageremployee.data.toUserMessage
import com.example.ptmanageremployee.domain.model.SwapRequestDetailDto
import com.example.ptmanageremployee.domain.model.conflictsWith
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.time.LocalDate

/** 대타요청 상세. 조회(GET /api/swap-requests/{id}) + 지원(POST .../applications). */
class SwapDetailActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val swapRequestId = intent.getLongExtra(Extras.SWAP_REQUEST_ID, -1L)
        if (swapRequestId <= 0) {
            toast("대타요청을 찾을 수 없습니다.")
            finish()
            return
        }

        setPtmContent {
            val scope = rememberCoroutineScope()
            var reloadTick by remember { mutableIntStateOf(0) }
            var detail by remember { mutableStateOf<SwapRequestDetailDto?>(null) }
            var applying by remember { mutableStateOf(false) }

            LaunchedEffect(swapRequestId, reloadTick) {
                try {
                    detail = Network.api.getSwapRequest(swapRequestId)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (e: Exception) {
                    toast(e.toUserMessage())
                    finish()
                }
            }

            val current = detail
            val myId = TokenStore.userId
            val alreadyApplied = current?.applications?.any { it.applicantId == myId } == true
            val isMine = current?.requesterId == myId
            val showActionBar = current != null && current.status == "PENDING" && !isMine

            PtmScreenScaffold(
                title = "대타요청 상세",
                onBack = { finish() },
                bottomBar = if (showActionBar) {
                    {
                        PtmFloatingActionBar {
                            PtmPrimaryButton(
                                text = if (alreadyApplied) "이미 지원함" else "이 대타에 지원하기",
                                enabled = !alreadyApplied,
                                loading = applying,
                                modifier = Modifier.fillMaxWidth(),
                                onClick = {
                                    applying = true
                                    scope.launch {
                                        try {
                                            val shift = current?.shift
                                            val date = shift?.workDate?.let { LocalDate.parse(it) }
                                            if (date != null) {
                                                val assigned = Network.api.getShifts(
                                                    employeeId = "me",
                                                    from = date.minusDays(1).toString(),
                                                    to = date.plusDays(1).toString(),
                                                )
                                                if (assigned.any { shift.conflictsWith(it) }) {
                                                    toast("같은 시간대에 이미 근무가 있어 지원할 수 없습니다.")
                                                    applying = false
                                                    return@launch
                                                }
                                            }
                                            Network.api.applyToSwap(swapRequestId)
                                            toast("대타에 지원했어요")
                                            reloadTick++
                                        } catch (cancelled: CancellationException) {
                                            throw cancelled
                                        } catch (e: Exception) {
                                            toast(e.toUserMessage())
                                        } finally {
                                            applying = false
                                        }
                                    }
                                },
                            )
                        }
                    }
                } else null,
            ) { innerPadding ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = PtmDimens.ScreenPadding, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    if (current != null) {
                        val shift = current.shift
                        PtmCard {
                            PtmSwapStatusBadge(current.status)
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = if (shift != null) {
                                    "${shift.workDate ?: ""} ${shiftTimeRange(shift.startTime, shift.endTime)}".trim()
                                } else {
                                    "대타요청 #${current.id}"
                                },
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                color = PtmColors.TextPrimary,
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "상태 · ${detailStatusLabel(current.status)}",
                                fontSize = 13.sp,
                                color = PtmColors.TextTertiary,
                            )
                            HorizontalDivider(
                                modifier = Modifier.padding(vertical = 16.dp),
                                color = PtmColors.Divider,
                            )
                            Text("사유", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = PtmColors.TextTertiary)
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = current.reason ?: "사유 없음",
                                fontSize = 15.sp,
                                lineHeight = 22.sp,
                                color = PtmColors.TextSecondary,
                            )
                        }
                    }
                }
            }
        }
    }

    private fun detailStatusLabel(status: String?): String = when (status) {
        "PENDING" -> "대기 중"
        "APPROVED" -> "승인됨"
        "REJECTED" -> "거절됨"
        else -> status ?: ""
    }
}
