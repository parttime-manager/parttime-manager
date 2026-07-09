package com.example.ptmanageremployer.presentation.view

import com.example.ptmanageremployer.data.Network
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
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
import androidx.compose.ui.unit.sp
import com.example.ptmanageremployer.data.TokenStore
import com.example.ptmanageremployer.data.roleLabel
import com.example.ptmanageremployer.data.toUserMessage
import com.example.ptmanageremployer.domain.model.DecisionRequest
import com.example.ptmanageremployer.domain.model.JoinRequestDto
import com.example.ptmanageremployer.domain.model.UserDto
import com.example.ptmanageremployer.domain.model.WorkplaceDto
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

class MembersActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val workplaceId = TokenStore.workplaceId

        setPtmContent {
            val scope = rememberCoroutineScope()
            var reloadTick by remember { mutableIntStateOf(0) }
            var workplace by remember { mutableStateOf<WorkplaceDto?>(null) }
            var pending by remember { mutableStateOf<List<JoinRequestDto>>(emptyList()) }
            var members by remember { mutableStateOf<List<UserDto>>(emptyList()) }
            var removeTarget by remember { mutableStateOf<UserDto?>(null) }
            var busyRequestId by remember { mutableStateOf<Long?>(null) }

            LaunchedEffect(workplaceId, reloadTick) {
                if (workplaceId <= 0) {
                    toast("소속 매장이 없습니다.")
                    return@LaunchedEffect
                }
                launch { workplace = runCatching { Network.api.getWorkplace(workplaceId) }.getOrNull() }
                launch {
                    try {
                        pending = Network.api.getJoinRequests(workplaceId, status = "PENDING")
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (e: Exception) {
                        toast(e.toUserMessage())
                    }
                }
                launch {
                    try {
                        members = Network.api.getMembers(workplaceId)
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (e: Exception) {
                        toast(e.toUserMessage())
                    }
                }
            }

            removeTarget?.let { member ->
                PtmConfirmDialog(
                    title = "멤버 내보내기",
                    message = "${member.name ?: "이 멤버"}님을 매장에서 내보낼까요?",
                    confirmText = "내보내기",
                    isDestructive = true,
                    onConfirm = {
                        scope.launch {
                            try {
                                Network.api.removeMember(workplaceId, member.id)
                                toast("내보냈어요")
                                reloadTick++
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (e: Exception) {
                                toast(e.toUserMessage())
                            }
                        }
                    },
                    onDismiss = { removeTarget = null },
                )
            }

            fun decide(req: JoinRequestDto, decision: String) {
                busyRequestId = req.id
                scope.launch {
                    try {
                        Network.api.decideJoinRequest(req.id, DecisionRequest(decision))
                        toast(if (decision == "APPROVE") "가입을 승인했어요" else "가입을 거절했어요")
                        reloadTick++
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (e: Exception) {
                        toast(e.toUserMessage())
                    } finally {
                        busyRequestId = null
                    }
                }
            }

            PtmScreenScaffold(
                title = "매장 멤버 관리",
                onBack = { finish() },
            ) { innerPadding ->
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentPadding = PaddingValues(
                        horizontal = PtmDimens.ScreenPadding,
                        vertical = 16.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    item {
                        val code = workplace?.inviteCode
                        PtmCard(containerColor = PtmColors.BrandBg, borderColor = PtmColors.BrandBorder) {
                            Text("매장 초대코드", fontSize = 13.sp, color = PtmColors.Brand, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = code ?: "불러오는 중…",
                                fontSize = 26.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 3.sp,
                                color = PtmColors.TextPrimary,
                            )
                            Spacer(Modifier.height(14.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                PtmOutlineButton(
                                    text = "복사",
                                    enabled = !code.isNullOrBlank(),
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        val value = code ?: return@PtmOutlineButton
                                        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        clipboard.setPrimaryClip(ClipData.newPlainText("초대코드", value))
                                        toast("초대코드를 복사했어요")
                                    },
                                )
                                PtmPrimaryButton(
                                    text = "공유",
                                    enabled = !code.isNullOrBlank(),
                                    modifier = Modifier.weight(1f),
                                    onClick = {
                                        val value = code ?: return@PtmPrimaryButton
                                        val share = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(
                                                Intent.EXTRA_TEXT,
                                                "[${workplace?.name ?: "매장"}] 초대코드: $value\n" +
                                                    "PTManager 직원 앱에서 이 코드로 매장에 참여하세요.",
                                            )
                                        }
                                        startActivity(Intent.createChooser(share, "초대코드 공유"))
                                    },
                                )
                            }
                        }
                    }

                    item {
                        PtmSectionHeader("가입 승인 대기 ${pending.size}")
                    }
                    if (pending.isEmpty()) {
                        item { PtmEmptyState("승인 대기 중인 가입 신청이 없습니다.") }
                    } else {
                        items(pending, key = { "req-${it.id}" }) { req ->
                            val isBusy = busyRequestId == req.id
                            PtmCard(contentPadding = PaddingValues(16.dp)) {
                                Text(
                                    text = req.userName ?: "신청자 #${req.userId}",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = PtmColors.TextPrimary,
                                )
                                Spacer(Modifier.height(2.dp))
                                Text("매장 참여 신청", fontSize = 13.sp, color = PtmColors.TextTertiary)
                                Spacer(Modifier.height(12.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    PtmDangerButton(
                                        text = "거절",
                                        enabled = !isBusy,
                                        modifier = Modifier.weight(1f),
                                        onClick = { decide(req, "REJECT") },
                                    )
                                    PtmPrimaryButton(
                                        text = "승인",
                                        enabled = !isBusy,
                                        loading = isBusy,
                                        modifier = Modifier.weight(1f),
                                        onClick = { decide(req, "APPROVE") },
                                    )
                                }
                            }
                        }
                    }

                    item {
                        PtmSectionHeader("멤버 ${members.size}명")
                    }
                    items(members, key = { "member-${it.id}" }) { member ->
                        val base = roleLabel(member)
                        val sub = if (member.role == "EMPLOYEE") {
                            "$base · 시급 ${member.hourlyWage ?: 0}원"
                        } else {
                            base
                        }
                        PtmMemberCard(
                            member = member,
                            subtitle = sub,
                            isMe = member.id == TokenStore.userId,
                            onRemove = if (member.id != TokenStore.userId) {
                                { removeTarget = member }
                            } else null,
                        )
                    }
                }
            }
        }
    }
}
