package com.example.ptmanagercommon.presentation.view

import com.example.ptmanagercommon.data.Network
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.ptmanagercommon.R
import com.example.ptmanagercommon.data.TokenStore
import com.example.ptmanagercommon.data.toUserMessage
import com.example.ptmanagercommon.domain.model.UpdateProfileRequest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

class ProfileEditActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setPtmContent {
            val scope = rememberCoroutineScope()
            var name by remember { mutableStateOf(TokenStore.name ?: "") }
            var saving by remember { mutableStateOf(false) }

            PtmScreenScaffold(
                title = "프로필 수정",
                onBack = { finish() },
                bottomBar = {
                    PtmFloatingActionBar {
                        PtmPrimaryButton(
                            text = "저장하기",
                            loading = saving,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                val trimmed = name.trim()
                                if (trimmed.isEmpty()) {
                                    toast("이름을 입력해 주세요.")
                                    return@PtmPrimaryButton
                                }
                                saving = true
                                scope.launch {
                                    try {
                                        TokenStore.updateUser(
                                            Network.api.updateProfile(UpdateProfileRequest(trimmed)),
                                        )
                                        toast("저장되었습니다")
                                        finish()
                                    } catch (cancelled: CancellationException) {
                                        throw cancelled
                                    } catch (e: Exception) {
                                        toast(e.toUserMessage())
                                        saving = false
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
                        .padding(horizontal = PtmDimens.ScreenPadding, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    PtmCard {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            PtmTextField(
                                value = name,
                                onValueChange = { name = it },
                                label = "이름",
                                placeholder = "이름을 입력하세요",
                            )
                            PtmInfoRow("이메일", TokenStore.email ?: "-")
                            PtmInfoRow(
                                label = stringResource(R.string.profile_role_label),
                                value = if (TokenStore.role == "EMPLOYER") "사장님" else "알바",
                            )
                        }
                    }
                }
            }
        }
    }
}
