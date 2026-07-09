package com.example.ptmanageremployee.presentation.view

import com.example.ptmanageremployee.data.Network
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.ptmanageremployee.R
import com.example.ptmanageremployee.data.Extras
import com.example.ptmanageremployee.data.TokenStore
import com.example.ptmanageremployee.data.toUserMessage
import com.example.ptmanageremployee.domain.model.NoticeDto
import kotlinx.coroutines.CancellationException

/** 직원용 공지 전체 목록(읽기 전용). 탭 → 상세. */
class NoticeListActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setPtmContent {
            val resumeTick = rememberResumeCounter()
            var notices by remember { mutableStateOf<List<NoticeDto>>(emptyList()) }
            var loaded by remember { mutableStateOf(false) }

            LaunchedEffect(resumeTick) {
                val workplaceId = TokenStore.workplaceId
                if (workplaceId <= 0) {
                    notices = emptyList()
                    loaded = true
                    return@LaunchedEffect
                }
                try {
                    notices = Network.api.getNotices(workplaceId, page = 0, size = 100).content
                    runCatching { Network.api.markNoticesRead() }
                    loaded = true
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (e: Exception) {
                    toast(e.toUserMessage())
                    loaded = true
                }
            }

            PtmScreenScaffold(
                title = "공지사항",
                onBack = { finish() },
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
                            )
                        }
                    }
                }
            }
        }
    }
}
