package com.example.ptmanagercommon.presentation.view

import com.example.ptmanagercommon.data.Network
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ptmanagercommon.data.Extras
import com.example.ptmanagercommon.data.TokenStore
import com.example.ptmanagercommon.data.handoverCategoryLabel
import com.example.ptmanagercommon.data.metaLine
import com.example.ptmanagercommon.data.toUserMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** 인수인계 노트 상세. 목록에서 넘겨받은 값을 그대로 표시한다(별도 단건 조회 API 없음). */
class HandoverDetailActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val handoverId = intent.getLongExtra(Extras.HANDOVER_ID, -1L)
        val category = intent.getStringExtra(Extras.HANDOVER_CATEGORY)
        val title = intent.getStringExtra(Extras.HANDOVER_TITLE).orEmpty()
        val content = intent.getStringExtra(Extras.HANDOVER_CONTENT).orEmpty()
        val authorId = intent.getLongExtra(Extras.HANDOVER_AUTHOR_ID, -1L)
        val authorName = intent.getStringExtra(Extras.HANDOVER_AUTHOR_NAME)
        val createdAt = intent.getStringExtra(Extras.HANDOVER_CREATED_AT)
        val canDelete = handoverId > 0 && authorId == TokenStore.userId

        setPtmContent {
            val scope = rememberCoroutineScope()
            var confirmDelete by remember { mutableStateOf(false) }

            if (confirmDelete) {
                PtmConfirmDialog(
                    title = "인수인계 삭제",
                    message = "이 노트를 삭제할까요?",
                    confirmText = "삭제",
                    isDestructive = true,
                    onConfirm = {
                        scope.launch {
                            try {
                                Network.api.deleteHandover(handoverId)
                                toast("삭제했어요")
                                finish()
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (e: Exception) {
                                toast(e.toUserMessage())
                            }
                        }
                    },
                    onDismiss = { confirmDelete = false },
                )
            }

            PtmScreenScaffold(
                title = "인수인계 상세",
                onBack = { finish() },
                trailingAction = if (canDelete) {
                    {
                        TextButton(onClick = { confirmDelete = true }) {
                            Text("삭제", color = PtmColors.AccentRed, fontWeight = FontWeight.SemiBold)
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
                ) {
                    PtmCard {
                        PtmBadge(
                            text = handoverCategoryLabel(category),
                            backgroundColor = PtmColors.CatHandoverBg,
                            contentColor = PtmColors.CatHandover,
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = title,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = PtmColors.TextPrimary,
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = metaLine(authorName, createdAt, "작성자"),
                            fontSize = 13.sp,
                            color = PtmColors.TextTertiary,
                        )
                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 16.dp),
                            color = PtmColors.Divider,
                        )
                        Text(
                            text = content,
                            fontSize = 15.sp,
                            lineHeight = 23.sp,
                            color = PtmColors.TextSecondary,
                        )
                    }
                }
            }
        }
    }
}
