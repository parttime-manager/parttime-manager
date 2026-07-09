package com.example.ptmanageremployee.presentation.view

import com.example.ptmanageremployee.data.Network
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ptmanageremployee.data.Extras
import com.example.ptmanageremployee.data.shiftTimeRange
import com.example.ptmanageremployee.data.toUserMessage
import com.example.ptmanageremployee.domain.model.CheckInRequest
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/**
 * 매장 QR을 스캔해 출근/퇴근을 기록한다.
 * 근무 상태에 따라 모드가 자동 전환된다: 출근 전→출근, 출근함→퇴근, 퇴근함→완료.
 */
class CheckInActivity : ComponentActivity() {
    private enum class Mode { CHECK_IN, CHECK_OUT, DONE }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val shiftId = intent.getLongExtra(Extras.SHIFT_ID, -1L)

        setPtmContent {
            val scope = rememberCoroutineScope()
            var reloadTick by remember { mutableIntStateOf(0) }
            var mode by remember { mutableStateOf(Mode.CHECK_IN) }
            var shiftLoaded by remember { mutableStateOf(false) }
            var loading by remember { mutableStateOf(shiftId > 0) }
            var submitting by remember { mutableStateOf(false) }
            var shiftLabel by remember {
                mutableStateOf(
                    if (shiftId > 0) "근무 정보 확인 중…" else "근무 정보가 없어요. 뒤로 돌아가 스케줄을 확인해 주세요.",
                )
            }
            var workplaceName by remember { mutableStateOf("") }

            LaunchedEffect(shiftId, reloadTick) {
                if (shiftId <= 0) return@LaunchedEffect
                loading = true
                shiftLoaded = false
                try {
                    val shift = Network.api.getShift(shiftId)
                    shiftLabel = "${shift.workDate ?: ""} · ${shiftTimeRange(shift.startTime, shift.endTime)} 근무"
                    workplaceName = shift.workplaceName.orEmpty()
                    mode = when {
                        shift.checkedOutAt != null -> Mode.DONE
                        shift.checkedInAt != null -> Mode.CHECK_OUT
                        else -> Mode.CHECK_IN
                    }
                    shiftLoaded = true
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    shiftLabel = "근무 정보를 불러오지 못했어요. 연결 상태를 확인해 주세요."
                    shiftLoaded = false
                } finally {
                    loading = false
                }
            }

            val scanLauncher = rememberLauncherForActivityResult(ScanContract()) { result ->
                val token = result.contents
                if (token.isNullOrBlank()) {
                    toast("QR 스캔이 취소되었습니다.")
                    return@rememberLauncherForActivityResult
                }
                submitting = true
                scope.launch {
                    try {
                        if (mode == Mode.CHECK_IN) {
                            Network.api.checkIn(shiftId, CheckInRequest(qrToken = token))
                            toast("출근 처리되었습니다")
                        } else {
                            Network.api.checkOut(shiftId, CheckInRequest(qrToken = token))
                            toast("퇴근 처리되었습니다")
                        }
                        reloadTick++
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (e: Exception) {
                        toast(e.toUserMessage())
                    } finally {
                        submitting = false
                    }
                }
            }

            val buttonLabel = when {
                loading -> "근무 정보 확인 중"
                shiftId <= 0 -> "출근하기"
                !shiftLoaded -> "다시 시도하기"
                mode == Mode.CHECK_IN -> "출근하기"
                mode == Mode.CHECK_OUT -> "퇴근하기"
                else -> "근무 완료"
            }

            PtmScreenScaffold(
                title = "QR 출퇴근",
                onBack = { finish() },
                bottomBar = {
                    PtmFloatingActionBar {
                        PtmPrimaryButton(
                            text = buttonLabel,
                            enabled = shiftId > 0 && !loading && (!shiftLoaded || mode != Mode.DONE),
                            loading = submitting,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                if (shiftId <= 0) {
                                    toast("오늘 예정된 근무가 없습니다.")
                                    return@PtmPrimaryButton
                                }
                                if (!shiftLoaded) {
                                    reloadTick++
                                    return@PtmPrimaryButton
                                }
                                if (mode == Mode.DONE) return@PtmPrimaryButton
                                val prompt = if (mode == Mode.CHECK_IN) {
                                    "매장 출근 QR을 스캔하세요"
                                } else {
                                    "매장 QR을 스캔해 퇴근하세요"
                                }
                                scanLauncher.launch(
                                    ScanOptions()
                                        .setPrompt(prompt)
                                        .setBeepEnabled(false)
                                        .setOrientationLocked(false),
                                )
                            },
                        )
                    }
                },
            ) { innerPadding ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .padding(horizontal = PtmDimens.ScreenPadding, vertical = 24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    PtmCard {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(96.dp)
                                    .clip(CircleShape)
                                    .background(PtmColors.BrandChip),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.QrCodeScanner,
                                    contentDescription = "QR 스캔",
                                    tint = PtmColors.Brand,
                                    modifier = Modifier.size(48.dp),
                                )
                            }
                            Spacer(Modifier.height(20.dp))
                            if (workplaceName.isNotBlank()) {
                                Text(
                                    text = workplaceName,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = PtmColors.Brand,
                                )
                                Spacer(Modifier.height(6.dp))
                            }
                            Text(
                                text = shiftLabel,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                                color = PtmColors.TextPrimary,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            }
        }
    }
}
