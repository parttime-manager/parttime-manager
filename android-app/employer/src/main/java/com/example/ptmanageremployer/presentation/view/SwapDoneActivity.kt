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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.ptmanageremployer.data.Extras
import com.example.ptmanageremployer.data.TokenStore
import com.example.ptmanageremployer.data.shiftTitle
import com.example.ptmanageremployer.data.toUserMessage
import com.example.ptmanageremployer.domain.model.SwapRequestDto
import kotlinx.coroutines.CancellationException

/**
 * 대타요청 전체 목록. 대기 중(PENDING)은 탭 가능한 승인 카드로, 처리 완료(APPROVED/REJECTED)는 읽기 전용으로 표시한다.
 */
class SwapDoneActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setPtmContent {
            val resumeTick = rememberResumeCounter()
            var pending by remember { mutableStateOf<List<SwapRequestDto>>(emptyList()) }
            var done by remember { mutableStateOf<List<SwapRequestDto>>(emptyList()) }
            var loaded by remember { mutableStateOf(false) }

            LaunchedEffect(resumeTick) {
                val workplaceId = TokenStore.workplaceId
                if (workplaceId <= 0) {
                    pending = emptyList()
                    done = emptyList()
                    loaded = true
                    return@LaunchedEffect
                }
                try {
                    val all = Network.api.getSwapRequests(workplaceId, view = "all")
                    pending = all.filter { it.status == "PENDING" }
                    done = all.filter { it.status == "APPROVED" || it.status == "REJECTED" }
                    loaded = true
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (e: Exception) {
                    toast(e.toUserMessage())
                    loaded = true
                }
            }

            PtmScreenScaffold(
                title = "대타요청 목록",
                onBack = { finish() },
            ) { innerPadding ->
                if (loaded && pending.isEmpty() && done.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                            .padding(PtmDimens.ScreenPadding),
                    ) {
                        PtmEmptyState("대타요청 내역이 없습니다.")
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
                        if (pending.isNotEmpty()) {
                            item { PtmSectionHeader("승인 대기 (${pending.size})") }
                            items(pending, key = { "p-${it.id}" }) { req ->
                                PtmSwapCard(
                                    title = shiftTitle(req),
                                    subtitle = req.reason ?: "사유 없음",
                                    badge = { PtmBadge("지원자 확인 →", PtmColors.BrandChip, PtmColors.Brand) },
                                    onClick = {
                                        startActivity(
                                            Intent(this@SwapDoneActivity, SubApprovalActivity::class.java)
                                                .putExtra(Extras.SWAP_REQUEST_ID, req.id),
                                        )
                                    },
                                )
                            }
                        }
                        if (done.isNotEmpty()) {
                            item { PtmSectionHeader("처리 완료 (${done.size})") }
                            items(done, key = { "d-${it.id}" }) { req ->
                                PtmSwapCard(
                                    title = shiftTitle(req),
                                    subtitle = req.reason ?: "사유 없음",
                                    badge = { PtmSwapStatusBadge(req.status) },
                                    onClick = null,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
