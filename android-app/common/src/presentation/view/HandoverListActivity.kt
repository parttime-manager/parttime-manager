package com.example.ptmanagercommon.presentation.view

import com.example.ptmanagercommon.data.Network
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ptmanagercommon.data.Extras
import com.example.ptmanagercommon.data.TokenStore
import com.example.ptmanagercommon.data.toUserMessage
import com.example.ptmanagercommon.domain.model.HandoverDto
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** 인수인계 노트 목록. 카테고리 필터 + 작성 진입 + 본인 노트 삭제. */
class HandoverListActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setPtmContent {
            val scope = rememberCoroutineScope()
            val resumeTick = rememberResumeCounter()
            var reloadTick by remember { mutableIntStateOf(0) }
            var selectedCategory by remember { mutableStateOf<String?>(null) }
            var notes by remember { mutableStateOf<List<HandoverDto>>(emptyList()) }
            var loaded by remember { mutableStateOf(false) }
            var deleteTarget by remember { mutableStateOf<HandoverDto?>(null) }

            val categories = listOf(
                null to "전체",
                "STOCK" to "#재고",
                "DEVICE" to "#기기오류",
                "CUSTOMER" to "#손님",
            )

            LaunchedEffect(selectedCategory, resumeTick, reloadTick) {
                val workplaceId = TokenStore.workplaceId
                if (workplaceId <= 0) {
                    notes = emptyList()
                    loaded = true
                    return@LaunchedEffect
                }
                try {
                    notes = Network.api.getHandovers(workplaceId, selectedCategory)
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
                    title = "인수인계 삭제",
                    message = "이 노트를 삭제할까요?",
                    confirmText = "삭제",
                    isDestructive = true,
                    onConfirm = {
                        scope.launch {
                            try {
                                Network.api.deleteHandover(target.id)
                                toast("삭제했어요")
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
                title = "인수인계",
                onBack = { finish() },
                trailingAction = {
                    TextButton(
                        onClick = { startActivity(Intent(this@HandoverListActivity, HandoverWriteActivity::class.java)) },
                    ) {
                        Text("작성", color = PtmColors.Brand, fontWeight = FontWeight.Bold)
                    }
                },
            ) { innerPadding ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = PtmDimens.ScreenPadding, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        categories.forEach { (code, label) ->
                            PtmFilterChip(
                                label = label,
                                selected = selectedCategory == code,
                                onClick = { selectedCategory = code },
                            )
                        }
                    }

                    if (loaded && notes.isEmpty()) {
                        Column(modifier = Modifier.padding(PtmDimens.ScreenPadding)) {
                            PtmEmptyState("등록된 인수인계가 없습니다.")
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                horizontal = PtmDimens.ScreenPadding,
                                vertical = 12.dp,
                            ),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(notes, key = { it.id }) { note ->
                                PtmHandoverCard(
                                    note = note,
                                    onClick = { openDetail(note) },
                                    onDelete = if (note.authorId == TokenStore.userId) {
                                        { deleteTarget = note }
                                    } else null,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    private fun openDetail(note: HandoverDto) {
        startActivity(
            Intent(this, HandoverDetailActivity::class.java)
                .putExtra(Extras.HANDOVER_ID, note.id)
                .putExtra(Extras.HANDOVER_CATEGORY, note.category)
                .putExtra(Extras.HANDOVER_TITLE, note.title)
                .putExtra(Extras.HANDOVER_CONTENT, note.content)
                .putExtra(Extras.HANDOVER_AUTHOR_ID, note.authorId ?: -1L)
                .putExtra(Extras.HANDOVER_AUTHOR_NAME, note.authorName)
                .putExtra(Extras.HANDOVER_CREATED_AT, note.createdAt),
        )
    }
}
