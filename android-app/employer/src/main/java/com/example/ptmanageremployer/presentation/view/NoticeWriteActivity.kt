package com.example.ptmanageremployer.presentation.view

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ptmanageremployer.data.Network
import com.example.ptmanageremployer.data.TokenStore
import com.example.ptmanageremployer.data.toUserMessage
import com.example.ptmanageremployer.domain.model.CreateNoticeRequest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody

class NoticeWriteActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setPtmContent {
            val scope = rememberCoroutineScope()
            var title by remember { mutableStateOf("") }
            var body by remember { mutableStateOf("") }
            val attachmentUrls = remember { mutableStateListOf<String>() }
            var attachStatus by remember { mutableStateOf("첨부 없음") }
            var submitting by remember { mutableStateOf(false) }

            fun upload(uri: Uri) {
                attachStatus = "업로드 중…"
                scope.launch {
                    try {
                        val bytes = contentResolver.openInputStream(uri)?.use { it.readBytes() }
                            ?: throw IllegalStateException("파일을 읽을 수 없습니다.")
                        val name = uri.lastPathSegment?.substringAfterLast('/') ?: "upload"
                        val media = contentResolver.getType(uri)
                        val part = MultipartBody.Part.createFormData("file", name, bytes.toRequestBody(media?.toMediaTypeOrNull()))
                        val attachment = Network.api.uploadAttachment(part)
                        attachment.fileUrl?.let { attachmentUrls.add(it) }
                        attachStatus = "첨부 ${attachmentUrls.size}개"
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (e: Exception) {
                        attachStatus = e.toUserMessage()
                    }
                }
            }

            val pickFile = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
                if (uri != null) upload(uri)
            }

            PtmScreenScaffold(
                title = "공지 작성",
                onBack = { finish() },
                bottomBar = {
                    PtmFloatingActionBar {
                        PtmPrimaryButton(
                            text = "공지 등록",
                            loading = submitting,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                val trimmedTitle = title.trim()
                                val trimmedBody = body.trim()
                                if (trimmedTitle.isEmpty() || trimmedBody.isEmpty()) {
                                    toast("제목과 내용을 입력해 주세요.")
                                    return@PtmPrimaryButton
                                }
                                val workplaceId = TokenStore.workplaceId
                                if (workplaceId <= 0) {
                                    toast("소속 매장이 없습니다.")
                                    return@PtmPrimaryButton
                                }
                                submitting = true
                                scope.launch {
                                    try {
                                        Network.api.createNotice(
                                            CreateNoticeRequest(
                                                workplaceId = workplaceId,
                                                title = trimmedTitle,
                                                body = trimmedBody,
                                                attachmentUrls = attachmentUrls.toList(),
                                            ),
                                        )
                                        toast("공지를 등록했어요")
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
                    PtmCard {
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            PtmTextField(
                                value = title,
                                onValueChange = { title = it },
                                label = "제목",
                                placeholder = "공지 제목을 입력하세요",
                            )
                            PtmTextField(
                                value = body,
                                onValueChange = { body = it },
                                label = "내용",
                                placeholder = "직원들에게 전달할 공지 내용을 입력하세요",
                                singleLine = false,
                                minLines = 6,
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(attachStatus, fontSize = 13.sp, color = PtmColors.TextTertiary)
                                PtmOutlineButton(
                                    text = "파일 첨부",
                                    onClick = { pickFile.launch("*/*") },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
