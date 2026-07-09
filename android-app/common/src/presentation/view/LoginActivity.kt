package com.example.ptmanagercommon.presentation.view

import com.example.ptmanagercommon.data.Network
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ptmanagercommon.BuildConfig
import com.example.ptmanagercommon.R
import com.example.ptmanagercommon.data.TokenStore
import com.example.ptmanagercommon.data.toUserMessage
import com.example.ptmanagercommon.domain.model.LoginRequest
import com.example.ptmanagercommon.domain.model.SignupRequest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

class LoginActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setPtmContent {
            val scope = rememberCoroutineScope()
            var signupMode by remember { mutableStateOf(false) }
            var name by remember { mutableStateOf("") }
            var email by remember { mutableStateOf("") }
            var password by remember { mutableStateOf("") }
            var submitting by remember { mutableStateOf(false) }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(PtmColors.SurfaceGray)
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = PtmDimens.ScreenPadding, vertical = 28.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(R.string.app_name),
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Bold,
                        color = PtmColors.TextPrimary,
                    )
                    Text(
                        text = if (signupMode) "새 계정을 만들어 시작하세요." else "이메일과 비밀번호로 로그인하세요.",
                        fontSize = 15.sp,
                        color = PtmColors.TextTertiary,
                    )
                }

                PtmCard {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        if (signupMode) {
                            PtmTextField(
                                value = name,
                                onValueChange = { name = it },
                                label = "이름",
                                placeholder = "홍길동",
                                modifier = Modifier.testTag("input_name"),
                            )
                        }
                        PtmTextField(
                            value = email,
                            onValueChange = { email = it },
                            label = "이메일",
                            placeholder = "name@example.com",
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                            modifier = Modifier.testTag("input_email"),
                        )
                        PtmTextField(
                            value = password,
                            onValueChange = { password = it },
                            label = "비밀번호",
                            placeholder = if (signupMode) "8자 이상 입력" else "비밀번호 입력",
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                            modifier = Modifier.testTag("input_password"),
                        )
                        Spacer(Modifier.height(4.dp))
                        PtmPrimaryButton(
                            text = if (signupMode) "회원가입" else "로그인",
                            loading = submitting,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("btn_submit"),
                            onClick = {
                                val trimmedEmail = email.trim()
                                if (trimmedEmail.isEmpty() || password.isEmpty()) {
                                    toast("이메일과 비밀번호를 입력해 주세요.")
                                    return@PtmPrimaryButton
                                }
                                if (signupMode) {
                                    val trimmedName = name.trim()
                                    if (trimmedName.isEmpty()) {
                                        toast("이름을 입력해 주세요.")
                                        return@PtmPrimaryButton
                                    }
                                    if (password.length < 8) {
                                        toast("비밀번호는 8자 이상이어야 합니다.")
                                        return@PtmPrimaryButton
                                    }
                                }
                                submitting = true
                                scope.launch {
                                    try {
                                        val token = if (signupMode) {
                                            Network.api.signup(
                                                SignupRequest(
                                                    email = trimmedEmail,
                                                    password = password,
                                                    name = name.trim(),
                                                    role = BuildConfig.APP_ROLE,
                                                ),
                                            )
                                        } else {
                                            Network.api.login(LoginRequest(trimmedEmail, password))
                                        }
                                        TokenStore.saveSession(token)
                                        routeAfterAuth()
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

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TextButton(
                        onClick = { signupMode = !signupMode },
                        modifier = Modifier.testTag("btn_signup"),
                    ) {
                        Text(
                            text = if (signupMode) "로그인으로 돌아가기" else "이메일로 회원가입",
                            color = PtmColors.Brand,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    PtmOutlineButton(
                        text = stringResource(R.string.store_action),
                        onClick = { startActivity(Intent(this@LoginActivity, storeActivity)) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("btn_store"),
                    )
                }
            }
        }
    }

    private fun routeAfterAuth() {
        val next = if (TokenStore.workplaceId > 0) MainActivity::class.java else storeActivity
        startActivity(Intent(this, next))
        finish()
    }
}
