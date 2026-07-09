package com.example.ptmanageremployer.presentation.view

import com.example.ptmanageremployer.data.Network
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
import com.example.ptmanageremployer.data.TokenStore
import com.example.ptmanageremployer.data.toUserMessage
import com.example.ptmanageremployer.domain.model.CreateWorkplaceRequest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

class CreateStoreActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setPtmContent {
            val scope = rememberCoroutineScope()
            var storeName by remember { mutableStateOf("") }
            var address by remember { mutableStateOf("") }
            var inviteCode by remember { mutableStateOf<String?>(null) }
            var submitting by remember { mutableStateOf(false) }

            PtmScreenScaffold(
                title = "새 매장 만들기",
                onBack = { finish() },
            ) { innerPadding ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .padding(horizontal = PtmDimens.ScreenPadding, vertical = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    val code = inviteCode
                    if (code == null) {
                        PtmCard {
                            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                PtmTextField(
                                    value = storeName,
                                    onValueChange = { storeName = it },
                                    label = "매장 이름",
                                    placeholder = "예: PT Manager Cafe",
                                )
                                PtmTextField(
                                    value = address,
                                    onValueChange = { address = it },
                                    label = "주소 (선택)",
                                    placeholder = "예: 서울 강남구",
                                )
                                Spacer(Modifier.height(4.dp))
                                PtmPrimaryButton(
                                    text = "매장 만들기",
                                    loading = submitting,
                                    modifier = Modifier.fillMaxWidth(),
                                    onClick = {
                                        val trimmedName = storeName.trim()
                                        if (trimmedName.isEmpty()) {
                                            toast("매장 이름을 입력해 주세요.")
                                            return@PtmPrimaryButton
                                        }
                                        submitting = true
                                        scope.launch {
                                            try {
                                                val workplace = Network.api.createWorkplace(
                                                    CreateWorkplaceRequest(
                                                        name = trimmedName,
                                                        address = address.trim().ifBlank { null },
                                                    ),
                                                )
                                                TokenStore.setWorkplaceId(workplace.id)
                                                inviteCode = workplace.inviteCode ?: "------"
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
                    } else {
                        PtmCard {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(
                                    text = "매장이 생성되었습니다",
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = PtmColors.TextPrimary,
                                )
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = "직원들에게 아래 초대 코드를 공유하세요",
                                    fontSize = 14.sp,
                                    color = PtmColors.TextSecondary,
                                )
                                Spacer(Modifier.height(18.dp))
                                Text(
                                    text = code,
                                    fontSize = 32.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 4.sp,
                                    color = PtmColors.Brand,
                                )
                                Spacer(Modifier.height(22.dp))
                                PtmPrimaryButton(
                                    text = "앱 시작하기",
                                    modifier = Modifier.fillMaxWidth(),
                                    onClick = {
                                        startActivity(Intent(this@CreateStoreActivity, MainActivity::class.java))
                                        finishAffinity()
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
