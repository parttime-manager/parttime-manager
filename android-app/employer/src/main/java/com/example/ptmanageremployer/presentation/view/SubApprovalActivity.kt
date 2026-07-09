package com.example.ptmanageremployer.presentation.view

import com.example.ptmanageremployer.data.Network
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ptmanageremployer.data.Extras
import com.example.ptmanageremployer.data.shiftTimeRange
import com.example.ptmanageremployer.data.swapStatusLabel
import com.example.ptmanageremployer.data.toUserMessage
import com.example.ptmanageremployer.domain.model.ApproveSwapRequest
import com.example.ptmanageremployer.domain.model.SwapRequestDetailDto
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

class SubApprovalActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val swapRequestId = intent.getLongExtra(Extras.SWAP_REQUEST_ID, -1L)

        setPtmContent {
            val scope = rememberCoroutineScope()
            var detail by remember { mutableStateOf<SwapRequestDetailDto?>(null) }
            var selectedApplicantId by remember { mutableStateOf<Long?>(null) }
            var submitting by remember { mutableStateOf(false) }

            LaunchedEffect(swapRequestId) {
                if (swapRequestId <= 0) return@LaunchedEffect
                try {
                    val loaded = Network.api.getSwapRequest(swapRequestId)
                    detail = loaded
                    selectedApplicantId = loaded.applications?.firstOrNull()?.applicantId
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (e: Exception) {
                    toast(e.toUserMessage())
                }
            }

            val current = detail
            val applicants = current?.applications.orEmpty()
            val showActions = current != null && current.status == "PENDING"

            PtmScreenScaffold(
                title = "대타 승인",
                onBack = { finish() },
                bottomBar = if (showActions) {
                    {
                        PtmFloatingActionBar {
                            PtmDangerButton(
                                text = "거절",
                                enabled = !submitting,
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    submitting = true
                                    scope.launch {
                                        try {
                                            Network.api.rejectSwap(swapRequestId)
                                            toast("대타요청을 거절했어요")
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
                            PtmPrimaryButton(
                                text = "승인",
                                loading = submitting,
                                modifier = Modifier.weight(1.5f),
                                onClick = {
                                    val applicantId = selectedApplicantId ?: applicants.firstOrNull()?.applicantId
                                    if (applicantId == null) {
                                        toast("지원자가 없어 승인할 수 없습니다.")
                                        return@PtmPrimaryButton
                                    }
                                    submitting = true
                                    scope.launch {
                                        try {
                                            Network.api.approveSwap(swapRequestId, ApproveSwapRequest(applicantId))
                                            toast("대타요청을 승인했어요")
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
                        PtmCard {
                            PtmSwapStatusBadge(current.status)
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = "대타요청 #${current.id}",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = PtmColors.TextPrimary,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = current.shift?.let {
                                    "${it.workDate ?: ""} ${shiftTimeRange(it.startTime, it.endTime)}"
                                } ?: "근무 정보 없음",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = PtmColors.Brand,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "상태 · ${swapStatusLabel(current.status)}",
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
                                color = PtmColors.TextSecondary,
                            )
                        }

                        PtmCard {
                            Text(
                                text = "지원자 (${applicants.size}명)",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = PtmColors.TextPrimary,
                            )
                            Spacer(Modifier.height(10.dp))
                            if (applicants.isEmpty()) {
                                Text("아직 지원자가 없습니다.", fontSize = 14.sp, color = PtmColors.TextTertiary)
                            } else {
                                applicants.forEach { app ->
                                    val id = app.applicantId
                                    val label = app.applicantName ?: id?.let { "지원자 #$it" } ?: "지원자"
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable(enabled = id != null) { selectedApplicantId = id }
                                            .padding(vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        RadioButton(
                                            selected = id != null && id == selectedApplicantId,
                                            onClick = { if (id != null) selectedApplicantId = id },
                                            colors = RadioButtonDefaults.colors(selectedColor = PtmColors.Brand),
                                        )
                                        Text(
                                            text = label,
                                            fontSize = 15.sp,
                                            color = PtmColors.TextPrimary,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
