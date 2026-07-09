package com.example.ptmanageremployer.presentation.view

import com.example.ptmanageremployer.data.Network
import android.os.Bundle
import androidx.lifecycle.ViewModelProvider
import com.example.ptmanageremployer.presentation.viewmodel.CorrectionViewModel
import androidx.activity.ComponentActivity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ptmanageremployer.data.Extras
import com.example.ptmanageremployer.data.TokenStore
import com.example.ptmanageremployer.data.shiftTimeRange
import com.example.ptmanageremployer.data.toUserMessage
import com.example.ptmanageremployer.domain.model.ShiftDto
import com.example.ptmanageremployer.domain.model.UpdateShiftRequest
import com.example.ptmanageremployer.domain.model.UserDto
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/** 근무 상세 화면. 근무를 수정(담당 알바·시간)하거나 삭제한다. (사장 앱) */
class ShiftDetailActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val corrections = ViewModelProvider(this)[CorrectionViewModel::class.java]
        val shiftId = intent.getLongExtra(Extras.SHIFT_ID, -1L)

        setPtmContent {
            val scope = rememberCoroutineScope()
            var reloadTick by remember { mutableIntStateOf(0) }
            var shift by remember { mutableStateOf<ShiftDto?>(null) }
            var confirmDelete by remember { mutableStateOf(false) }
            var memberChoices by remember { mutableStateOf<List<UserDto>?>(null) }
            var editingEmployeeId by remember { mutableStateOf<Long?>(null) }

            LaunchedEffect(shiftId, reloadTick) {
                if (shiftId <= 0) return@LaunchedEffect
                try {
                    shift = Network.api.getShift(shiftId)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (e: Exception) {
                    toast(e.toUserMessage())
                }
            }

            if (confirmDelete) {
                val s = shift
                if (s != null) {
                    PtmConfirmDialog(
                        title = "근무 삭제",
                        message = "${s.employeeName ?: "직원"}님의 ${shiftTimeRange(s.startTime, s.endTime)} 근무를 삭제할까요?",
                        confirmText = "삭제",
                        isDestructive = true,
                        onConfirm = {
                            scope.launch {
                                try {
                                    Network.api.deleteShift(shiftId)
                                    toast("근무를 삭제했어요")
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
            }

            memberChoices?.let { members ->
                val currentEmployeeId = shift?.employeeId
                AlertDialog(
                    onDismissRequest = { memberChoices = null },
                    containerColor = PtmColors.White,
                    title = { Text("근무 수정 — 알바 선택", fontWeight = FontWeight.Bold, color = PtmColors.TextPrimary) },
                    text = {
                        Column {
                            members.forEach { member ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            memberChoices = null
                                            editingEmployeeId = member.id
                                        }
                                        .padding(vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    RadioButton(
                                        selected = member.id == currentEmployeeId,
                                        onClick = {
                                            memberChoices = null
                                            editingEmployeeId = member.id
                                        },
                                        colors = RadioButtonDefaults.colors(selectedColor = PtmColors.Brand),
                                    )
                                    Text(
                                        text = member.name ?: "직원 #${member.id}",
                                        fontSize = 15.sp,
                                        color = PtmColors.TextPrimary,
                                    )
                                }
                            }
                        }
                    },
                    confirmButton = {},
                    dismissButton = {
                        TextButton(onClick = { memberChoices = null }) { Text("취소", color = PtmColors.TextTertiary) }
                    },
                )
            }

            editingEmployeeId?.let { empId ->
                val s = shift
                val (sh, sm) = hourMinuteOf(s?.startTime, 18, 0)
                val (eh, em) = hourMinuteOf(s?.endTime, 22, 0)
                PtmTimeRangePickerDialog(
                    initialStartHour = sh,
                    initialStartMinute = sm,
                    initialEndHour = eh,
                    initialEndMinute = em,
                    onPicked = { start, end ->
                        scope.launch {
                            try {
                                Network.api.updateShift(
                                    shiftId,
                                    UpdateShiftRequest(empId, s?.workDate, start, end),
                                )
                                toast("근무를 수정했어요")
                                reloadTick++
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (e: Exception) {
                                toast(e.toUserMessage())
                            }
                        }
                    },
                    onDismiss = { editingEmployeeId = null },
                )
            }

            PtmScreenScaffold(
                title = "근무 상세",
                onBack = { finish() },
                bottomBar = if (shift != null && corrections.history.isNullOrEmpty()) {
                    {
                        PtmFloatingActionBar {
                            PtmDangerButton(
                                text = "삭제",
                                onClick = { confirmDelete = true },
                                modifier = Modifier.weight(1f),
                            )
                            PtmPrimaryButton(
                                text = "근무 수정",
                                modifier = Modifier.weight(1.5f),
                                onClick = {
                                    val workplaceId = TokenStore.workplaceId
                                    if (workplaceId <= 0) return@PtmPrimaryButton
                                    scope.launch {
                                        val loaded = runCatching {
                                            Network.api.getMembers(workplaceId, role = "EMPLOYEE")
                                        }.getOrNull()
                                        if (loaded.isNullOrEmpty()) {
                                            toast("편성할 알바가 없습니다.")
                                        } else {
                                            memberChoices = loaded
                                        }
                                    }
                                },
                            )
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
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    val s = shift
                    PtmCard {
                        Text(s?.workDate ?: "-", fontSize = 14.sp, color = PtmColors.TextTertiary)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = s?.let { shiftTimeRange(it.startTime, it.endTime) } ?: "-",
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            color = PtmColors.TextPrimary,
                        )
                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 16.dp),
                            color = PtmColors.Divider,
                        )
                        PtmInfoRow("담당 직원", s?.employeeName ?: s?.employeeId?.let { "직원 #$it" } ?: "-")
                        PtmInfoRow("발행 상태", if (s?.published == false) "초안" else "발행됨")
                    }
                    if (s != null) CorrectionCard(s, corrections, employer = true)
                }
            }
        }
    }

    private fun hourMinuteOf(time: String?, defH: Int, defM: Int): Pair<Int, Int> {
        val parts = time?.split(":") ?: return defH to defM
        val h = parts.getOrNull(0)?.toIntOrNull() ?: defH
        val m = parts.getOrNull(1)?.toIntOrNull() ?: defM
        return h to m
    }
}
