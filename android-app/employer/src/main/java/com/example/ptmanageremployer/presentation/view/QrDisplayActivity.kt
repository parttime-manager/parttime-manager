package com.example.ptmanageremployer.presentation.view

import com.example.ptmanageremployer.domain.repository.AppDeps
import android.graphics.Bitmap
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.google.zxing.BarcodeFormat
import com.journeyapps.barcodescanner.BarcodeEncoder
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

class QrDisplayActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        val workplaceId = AppDeps.session.workplaceId
        if (workplaceId <= 0) {
            toast("소속 매장이 없습니다.")
            finish()
            return
        }

        setPtmContent {
            val lifecycle = LocalLifecycleOwner.current.lifecycle
            var bitmap by remember { mutableStateOf<Bitmap?>(null) }
            var error by remember { mutableStateOf<String?>(null) }
            var seconds by remember { mutableIntStateOf(45) }
            var retry by remember { mutableIntStateOf(0) }
            var locked by rememberSaveable { mutableStateOf(false) }

            LaunchedEffect(locked) { setSystemBarsVisible(!locked) }
            BackHandler(enabled = locked) {
                toast("고정 모드 종료 버튼을 눌러 주세요.")
            }

            LaunchedEffect(lifecycle, workplaceId, retry) {
                lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                    try {
                        while (isActive) {
                            try {
                                val token = AppDeps.workplaces.getQrToken(workplaceId).qrToken
                                bitmap = BarcodeEncoder().encodeBitmap(token, BarcodeFormat.QR_CODE, 768, 768)
                                error = null
                                for (remaining in 45 downTo 1) {
                                    seconds = remaining
                                    delay(1000)
                                }
                                bitmap = null
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (e: Exception) {
                                bitmap = null
                                error = e.toUserMessage()
                                delay(5000)
                            }
                        }
                    } finally {
                        bitmap = null
                        error = null
                    }
                }
            }

            QrDisplayScreen(
                bitmap = bitmap,
                seconds = seconds,
                error = error,
                locked = locked,
                onBack = { finish() },
                onRetry = { retry++ },
                onLockChange = { enabled ->
                    locked = enabled
                    // 정책상 화면 고정이 불가능한 기기에서도 앱의 뒤로가기는 차단한다.
                    if (enabled) runCatching { startLockTask() } else runCatching { stopLockTask() }
                },
            )
        }
    }

    private fun setSystemBarsVisible(visible: Boolean) {
        WindowCompat.setDecorFitsSystemWindows(window, visible)
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        if (visible) {
            controller.show(WindowInsetsCompat.Type.systemBars())
        } else {
            controller.hide(WindowInsetsCompat.Type.systemBars())
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }
}

@Composable
internal fun QrDisplayScreen(
    bitmap: Bitmap?,
    seconds: Int,
    error: String?,
    locked: Boolean,
    onBack: () -> Unit,
    onRetry: () -> Unit,
    onLockChange: (Boolean) -> Unit,
) {
    var confirm by rememberSaveable { mutableStateOf(false) }
    val action = if (locked) "고정 모드 종료" else "고정 모드 시작"

    PtmScreenScaffold(title = "출퇴근 QR", onBack = onBack.takeUnless { locked }) { innerPadding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(PtmDimens.ScreenPadding),
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            PtmCard {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    val ready = bitmap != null
                    val status = when {
                        ready -> "스캔 가능"
                        error != null -> "QR 발급 실패"
                        else -> "QR 준비 중"
                    }
                    PtmBadge(
                        text = status,
                        backgroundColor = when {
                            ready -> PtmColors.AccentGreenBg
                            error != null -> PtmColors.AccentRedBg
                            else -> PtmColors.BrandChip
                        },
                        contentColor = when {
                            ready -> PtmColors.AccentGreen
                            error != null -> PtmColors.AccentRed
                            else -> PtmColors.Brand
                        },
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                    Box(
                        modifier = Modifier.widthIn(max = 300.dp).fillMaxWidth().aspectRatio(1f),
                        contentAlignment = Alignment.Center,
                    ) {
                        when {
                            bitmap != null -> Image(bitmap.asImageBitmap(), "매장 출퇴근 QR 코드", Modifier.fillMaxSize())
                            error != null -> Text(error, color = PtmColors.TextSecondary, textAlign = TextAlign.Center)
                            else -> CircularProgressIndicator(color = PtmColors.Brand)
                        }
                    }
                    if (ready) {
                        Text("직원 앱에서 이 QR을 스캔하세요.", textAlign = TextAlign.Center, fontWeight = FontWeight.Bold)
                        Text("${seconds}초 후 자동 갱신", fontSize = 14.sp, color = PtmColors.TextSecondary)
                    } else if (error != null) {
                        Text("5초 간격으로 다시 시도합니다.", fontSize = 14.sp, color = PtmColors.TextSecondary)
                        PtmOutlineButton("지금 다시 시도", onRetry, Modifier.fillMaxWidth())
                    }
                }
            }

            PtmCard(containerColor = PtmColors.BrandLight, borderColor = PtmColors.BrandBorder) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    PtmSectionHeader(if (locked) "화면 고정 중" else "매장 기기에 화면 고정")
                    Text(
                        if (locked) "QR은 계속 자동 갱신됩니다." else "매장에 비치한 기기에서 이 화면을 계속 표시할 수 있어요.",
                        fontSize = 14.sp,
                        color = PtmColors.TextSecondary,
                    )
                    PtmPrimaryButton(action, { confirm = true }, Modifier.fillMaxWidth(), enabled = locked || bitmap != null)
                }
            }
        }
    }
    if (confirm) {
        PtmConfirmDialog(
            title = action,
            message = if (locked) "일반 QR 화면으로 돌아갑니다." else
                "이 기기에 QR을 계속 표시합니다. 기기에서 화면 고정 안내가 나오면 확인하세요.",
            confirmText = if (locked) "종료" else "시작",
            onConfirm = { onLockChange(!locked) },
            onDismiss = { confirm = false },
        )
    }
}
