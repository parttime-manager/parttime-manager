package com.example.ptmanagercommon.presentation.view

import com.example.ptmanagercommon.data.Network
import android.os.Bundle
import androidx.activity.ComponentActivity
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ptmanagercommon.data.TokenStore
import com.example.ptmanagercommon.data.toUserMessage
import com.example.ptmanagercommon.domain.model.CreateHandoverRequest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** 인수인계 노트 작성. 분류(칩) 1개 선택 + 제목 + 내용. */
class HandoverWriteActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setPtmContent {
            val scope = rememberCoroutineScope()
            var selectedCategory by remember { mutableStateOf("STOCK") }
            var title by remember { mutableStateOf("") }
            var content by remember { mutableStateOf("") }
            var submitting by remember { mutableStateOf(false) }

            val options = listOf(
                Triple("STOCK", "#재고", "chip_stock"),
                Triple("DEVICE", "#기기오류", "chip_device"),
                Triple("CUSTOMER", "#손님", "chip_customer"),
            )

            PtmScreenScaffold(
                title = "인수인계 작성",
                onBack = { finish() },
                bottomBar = {
                    PtmFloatingActionBar {
                        PtmPrimaryButton(
                            text = "등록하기",
                            loading = submitting,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                val trimmedTitle = title.trim()
                                val trimmedContent = content.trim()
                                if (trimmedTitle.isEmpty()) {
                                    toast("제목을 입력해 주세요.")
                                    return@PtmPrimaryButton
                                }
                                if (trimmedContent.isEmpty()) {
                                    toast("내용을 입력해 주세요.")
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
                                        Network.api.createHandover(
                                            CreateHandoverRequest(
                                                workplaceId = workplaceId,
                                                category = selectedCategory,
                                                title = trimmedTitle,
                                                content = trimmedContent,
                                            ),
                                        )
                                        toast("등록했어요")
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
                        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = "분류",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = PtmColors.TextSecondary,
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    options.forEach { (code, label, tag) ->
                                        val isSelected = selectedCategory == code
                                        PtmFilterChip(
                                            label = label,
                                            selected = isSelected,
                                            onClick = { selectedCategory = code },
                                            modifier = Modifier
                                                .testTag(tag)
                                                .semantics { selected = isSelected },
                                        )
                                    }
                                }
                            }
                            PtmTextField(
                                value = title,
                                onValueChange = { title = it },
                                label = "제목",
                                placeholder = "예: 우유 발주 필요",
                            )
                            PtmTextField(
                                value = content,
                                onValueChange = { content = it },
                                label = "내용",
                                placeholder = "다음 근무자에게 전달할 내용을 입력하세요",
                                singleLine = false,
                                minLines = 5,
                            )
                        }
                    }
                }
            }
        }
    }
}
