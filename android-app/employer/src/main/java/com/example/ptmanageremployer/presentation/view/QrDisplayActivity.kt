package com.example.ptmanageremployer.presentation.view

import com.example.ptmanageremployer.data.Network
import android.graphics.Bitmap
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalDensity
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
import com.example.ptmanageremployer.data.TokenStore
import com.example.ptmanageremployer.data.toUserMessage
import com.google.zxing.BarcodeFormat
import com.journeyapps.barcodescanner.BarcodeEncoder
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

/**
 * 매장 출근용 회전형 QR(45초 갱신)과 공기계 고정 모드를 Compose로 표시한다.
 */
class QrDisplayActivity : ComponentActivity() {
    private val refreshSeconds = 45

    @OptIn(ExperimentalFoundationApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        val workplaceId = TokenStore.workplaceId
        if (workplaceId <= 0) {
            toast("소속 매장이 없습니다.")
            finish()
            return
        }

        setPtmContent {
            val lifecycleOwner = LocalLifecycleOwner.current
            val qrSizeDp = 260.dp
            val qrPx = with(LocalDensity.current) { qrSizeDp.roundToPx() }

            var qrBitmap by remember { mutableStateOf<Bitmap?>(null) }
            var caption by remember { mutableStateOf("QR 코드를 불러오는 중…") }
            var locked by remember { mutableStateOf(false) }

            BackHandler(enabled = locked) {
                toast("고정 모드입니다. 잠금 버튼을 길게 눌러 해제하세요.")
            }

            LaunchedEffect(workplaceId, qrPx) {
                lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                    while (isActive) {
                        try {
                            val token = Network.api.getQrToken(workplaceId).qrToken
                            qrBitmap = BarcodeEncoder().encodeBitmap(token, BarcodeFormat.QR_CODE, qrPx, qrPx)
                            var remain = refreshSeconds
                            while (remain > 0 && isActive) {
                                caption = "직원에게 이 QR을 스캔하도록 안내하세요\n${remain}초 후 자동 갱신"
                                delay(1000)
                                remain--
                            }
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (e: Exception) {
                            caption = e.toUserMessage()
                            delay(5000)
                        }
                    }
                }
            }

            fun enterLock() {
                locked = true
                try { startLockTask() } catch (_: Exception) { /* 정책상 불가 기기: 뒤로가기 차단만 적용 */ }
                setSystemBarsVisible(false)
                toast("고정 모드 시작 — 버튼을 길게 누르면 해제됩니다.", long = true)
            }

            fun exitLock() {
                locked = false
                try { stopLockTask() } catch (_: Exception) { }
                setSystemBarsVisible(true)
            }

            PtmScreenScaffold(
                title = "매장 출근 QR",
                onBack = if (locked) null else { { finish() } },
            ) { innerPadding ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .padding(horizontal = PtmDimens.ScreenPadding, vertical = 20.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    PtmCard {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(vertical = 8.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(qrSizeDp + 16.dp)
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(PtmColors.White),
                                contentAlignment = Alignment.Center,
                            ) {
                                val bmp = qrBitmap
                                if (bmp != null) {
                                    Image(
                                        bitmap = bmp.asImageBitmap(),
                                        contentDescription = "매장 출근 QR 코드",
                                        modifier = Modifier.size(qrSizeDp),
                                    )
                                } else {
                                    CircularProgressIndicator(color = PtmColors.Brand)
                                }
                            }
                            Spacer(Modifier.height(18.dp))
                            Text(
                                text = caption,
                                fontSize = 14.sp,
                                lineHeight = 20.sp,
                                color = PtmColors.TextSecondary,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }

                    Spacer(Modifier.height(24.dp))

                    Surface(
                        shape = CircleShape,
                        color = if (locked) PtmColors.Brand else PtmColors.White,
                        border = BorderStroke(1.dp, PtmColors.Brand),
                        modifier = Modifier
                            .clip(CircleShape)
                            .combinedClickable(
                                onClick = { if (!locked) enterLock() },
                                onLongClick = { if (locked) exitLock() },
                            ),
                    ) {
                        Text(
                            text = if (locked) "🔓  길게 눌러 잠금 해제" else "🔒  공기계 고정 모드",
                            color = if (locked) PtmColors.White else PtmColors.Brand,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 14.dp),
                        )
                    }
                }
            }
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
