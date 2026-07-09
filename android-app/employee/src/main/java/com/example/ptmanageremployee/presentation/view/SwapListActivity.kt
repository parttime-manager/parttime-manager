package com.example.ptmanageremployee.presentation.view

import com.example.ptmanageremployee.data.Network
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import com.example.ptmanageremployee.data.Extras
import com.example.ptmanageremployee.data.TokenStore
import com.example.ptmanageremployee.data.shiftTitle
import com.example.ptmanageremployee.data.swapStatusLabel
import com.example.ptmanageremployee.data.toUserMessage
import com.example.ptmanageremployee.domain.model.SwapApplicationDto
import com.example.ptmanageremployee.domain.model.SwapRequestDto
import kotlinx.coroutines.CancellationException

/**
 * 직원 대타 화면. 지원 가능(open)·내 요청(mine)·내 지원(applications) 3개 관점을 조회한다.
 */
class SwapListActivity : ComponentActivity() {
    private enum class Tab(val label: String) {
        OPEN("지원 가능"),
        MINE("내 요청"),
        APPLIED("내 지원"),
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setPtmContent {
            val resumeTick = rememberResumeCounter()
            var selectedTab by remember { mutableStateOf(Tab.OPEN) }
            var requests by remember { mutableStateOf<List<SwapRequestDto>>(emptyList()) }
            var applications by remember { mutableStateOf<List<SwapApplicationDto>>(emptyList()) }
            var loaded by remember { mutableStateOf(false) }

            LaunchedEffect(selectedTab, resumeTick) {
                val workplaceId = TokenStore.workplaceId
                if (workplaceId <= 0) {
                    requests = emptyList()
                    applications = emptyList()
                    loaded = true
                    return@LaunchedEffect
                }
                try {
                    when (selectedTab) {
                        Tab.OPEN -> requests = Network.api.getSwapRequests(workplaceId, view = "open")
                        Tab.MINE -> requests = Network.api.getSwapRequests(workplaceId, view = "mine")
                        Tab.APPLIED -> applications = Network.api.getMySwapApplications()
                    }
                    loaded = true
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (e: Exception) {
                    toast(e.toUserMessage())
                    loaded = true
                }
            }

            PtmScreenScaffold(
                title = "대타요청",
                onBack = { finish() },
            ) { innerPadding ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = PtmDimens.ScreenPadding, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Tab.entries.forEach { tab ->
                            PtmFilterChip(
                                label = tab.label,
                                selected = selectedTab == tab,
                                onClick = { selectedTab = tab },
                            )
                        }
                    }

                    val isEmpty = if (selectedTab == Tab.APPLIED) applications.isEmpty() else requests.isEmpty()
                    if (loaded && isEmpty) {
                        Column(modifier = Modifier.padding(PtmDimens.ScreenPadding)) {
                            PtmEmptyState("표시할 대타 내역이 없습니다.")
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
                            if (selectedTab == Tab.APPLIED) {
                                items(applications, key = { it.id }) { app ->
                                    PtmSwapCard(
                                        title = "대타 지원 #${app.swapRequestId ?: app.id}",
                                        subtitle = "지원 상태 · ${swapStatusLabel(app.status)}",
                                        badge = { PtmSwapStatusBadge(app.status) },
                                        onClick = app.swapRequestId?.let { id -> { openDetail(id) } },
                                    )
                                }
                            } else {
                                items(requests, key = { it.id }) { req ->
                                    PtmSwapCard(
                                        title = shiftTitle(req),
                                        subtitle = req.reason ?: "사유 없음",
                                        badge = {
                                            if (selectedTab == Tab.OPEN) {
                                                PtmSwapStatusBadge("PENDING", overrideLabel = "지원 가능")
                                            } else {
                                                PtmSwapStatusBadge(req.status)
                                            }
                                        },
                                        onClick = { openDetail(req.id) },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private fun openDetail(swapRequestId: Long) {
        startActivity(
            Intent(this, SwapDetailActivity::class.java).putExtra(Extras.SWAP_REQUEST_ID, swapRequestId),
        )
    }
}
