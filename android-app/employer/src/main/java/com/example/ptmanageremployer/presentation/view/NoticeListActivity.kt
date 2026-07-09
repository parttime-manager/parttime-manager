package com.example.ptmanageremployer.presentation.view

import com.example.ptmanageremployer.data.Network
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ptmanageremployer.R
import com.example.ptmanageremployer.data.Extras
import com.example.ptmanageremployer.data.TokenStore
import com.example.ptmanageremployer.data.toUserMessage
import com.example.ptmanageremployer.domain.model.NoticeDto
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** 매장 공지 목록. 조회(탭 → 상세) + 삭제(사장) + 작성 진입. */
class NoticeListActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setPtmContent {
            val scope = rememberCoroutineScope()
            val resumeTick = rememberResumeCounter()
            var reloadTick by remember { mutableIntStateOf(0) }
            var notices by remember { mutableStateOf<List<NoticeDto>>(emptyList()) }
            var loaded by remember { mutableStateOf(false) }
            var deleteTarget by remember { mutableStateOf<NoticeDto?>(null) }

            LaunchedEffect(resumeTick, reloadTick) {
                val workplaceId = TokenStore.workplaceId
                if (workplaceId <= 0) {
                    notices = emptyList()
                    loaded = true
                    return@LaunchedEffect
                }
                try {
                    notices = Network.api.getNotices(workplaceId, page = 0, size = 50).content
                    loaded = true
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (e: Exception) {
                    toast(e.toUserMessage())
                    loaded = true
                }
            }

            deleteTarget?.let { target ->
                PtmConfirmDialog(
                    title = "공지 삭제",
                    message = "'${target.title ?: "이 공지"}'를 삭제할까요?",
                    confirmText = "삭제",
                    isDestructive = true,
                    onConfirm = {
                        scope.launch {
                            try {
                                Network.api.deleteNotice(target.id)
                                toast("공지를 삭제했어요")
                                reloadTick++
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (e: Exception) {
                                toast(e.toUserMessage())
                            }
                        }
                    },
                    onDismiss = { deleteTarget = null },
                )
            }

            PtmScreenScaffold(
                title = "공지사항",
                onBack = { finish() },
                trailingAction = {
                    TextButton(
                        onClick = { startActivity(Intent(this@NoticeListActivity, NoticeWriteActivity::class.java)) },
                    ) {
                        Text("작성", color = PtmColors.Brand, fontWeight = FontWeight.Bold)
                    }
                },
            ) { innerPadding ->
                if (loaded && notices.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                            .padding(PtmDimens.ScreenPadding),
                    ) {
                        PtmEmptyState(stringResource(R.string.home_no_notice))
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                        contentPadding = PaddingValues(
                            horizontal = PtmDimens.ScreenPadding,
                            vertical = 16.dp,
                        ),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(notices, key = { it.id }) { notice ->
                            PtmNoticeCard(
                                notice = notice,
                                onClick = {
                                    startActivity(
                                        Intent(this@NoticeListActivity, NoticeDetailActivity::class.java)
                                            .putExtra(Extras.NOTICE_ID, notice.id),
                                    )
                                },
                                onDelete = { deleteTarget = notice },
                            )
                        }
                    }
                }
            }
        }
    }
}
