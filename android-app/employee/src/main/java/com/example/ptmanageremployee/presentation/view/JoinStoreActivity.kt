package com.example.ptmanageremployee.presentation.view

import com.example.ptmanageremployee.data.Network
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import com.example.ptmanageremployee.data.TokenStore
import com.example.ptmanageremployee.data.toUserMessage
import com.example.ptmanageremployee.domain.model.CreateJoinRequest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class JoinStoreActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setPtmContent {
            val scope = rememberCoroutineScope()
            var inviteCode by remember { mutableStateOf("") }
            var pending by remember { mutableStateOf(false) }
            var submitting by remember { mutableStateOf(false) }
            var checking by remember { mutableStateOf(false) }

            LaunchedEffect(pending) {
                if (!pending) return@LaunchedEffect
                while (isActive) {
                    runCatching { enterMainIfApproved() }
                    delay(5_000)
                }
            }

            PtmScreenScaffold(
                title = "매장 참여",
                onBack = { finish() },
            ) { innerPadding ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .padding(horizontal = PtmDimens.ScreenPadding, vertical = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    if (!pending) {
                        PtmCard {
                            Text(
                                text = "사장님께 받은 초대 코드를 입력하세요",
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                                color = PtmColors.TextPrimary,
                            )
                            Spacer(Modifier.height(14.dp))
                            PtmTextField(
                                value = inviteCode,
                                onValueChange = { inviteCode = it },
                                label = "초대 코드",
                                placeholder = "예: CAFE01",
                            )
                            Spacer(Modifier.height(16.dp))
                            PtmPrimaryButton(
                                text = "참여 신청하기",
                                loading = submitting,
                                modifier = Modifier.fillMaxWidth(),
                                onClick = {
                                    val code = inviteCode.trim()
                                    if (code.isEmpty()) {
                                        toast("초대 코드를 입력해 주세요.")
                                        return@PtmPrimaryButton
                                    }
                                    submitting = true
                                    scope.launch {
                                        try {
                                            Network.api.createJoinRequest(CreateJoinRequest(code))
                                            pending = true
                                        } catch (cancelled: CancellationException) {
                                            throw cancelled
                                        } catch (e: Exception) {
                                            toast(e.toUserMessage())
                                        } finally {
                                            submitting = false
                                        }
                                    }
                                },
                            )
                        }
                    } else {
                        PtmCard {
                            Text(
                                text = "승인 대기 중입니다",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = PtmColors.TextPrimary,
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = "사장님이 가입 신청을 승인하면 자동으로 홈 화면으로 이동합니다.",
                                fontSize = 14.sp,
                                color = PtmColors.TextSecondary,
                            )
                            Spacer(Modifier.height(18.dp))
                            PtmPrimaryButton(
                                text = "승인 여부 확인하기",
                                loading = checking,
                                modifier = Modifier.fillMaxWidth(),
                                onClick = {
                                    checking = true
                                    scope.launch {
                                        try {
                                            if (!enterMainIfApproved()) {
                                                toast("아직 사장님 승인 대기 중입니다.")
                                            }
                                        } catch (cancelled: CancellationException) {
                                            throw cancelled
                                        } catch (e: Exception) {
                                            toast(e.toUserMessage())
                                        } finally {
                                            checking = false
                                        }
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }
    }

    private suspend fun enterMainIfApproved(): Boolean {
        val me = Network.api.me()
        TokenStore.updateUser(me)
        if (TokenStore.workplaceId <= 0) return false
        startActivity(Intent(this, MainActivity::class.java))
        finishAffinity()
        return true
    }
}
