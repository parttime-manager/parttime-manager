package com.example.ptmanageremployer.presentation.view

import com.example.ptmanageremployer.domain.repository.AppDeps
import com.example.ptmanageremployer.domain.model.estimatedCost
import com.example.ptmanageremployer.domain.model.shiftHours
import com.example.ptmanageremployer.domain.model.weekBucketIndex
import androidx.core.content.edit
import android.app.Activity
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ptmanageremployer.R
import com.example.ptmanageremployer.domain.model.CreateShiftRequest
import com.example.ptmanageremployer.domain.model.HandoverDto
import com.example.ptmanageremployer.domain.model.NoticeDto
import com.example.ptmanageremployer.domain.model.NotificationSettingDto
import com.example.ptmanageremployer.domain.model.PayrollItem
import com.example.ptmanageremployer.domain.model.PayrollSummary
import com.example.ptmanageremployer.domain.model.ShiftDto
import com.example.ptmanageremployer.domain.model.SwapRequestDto
import com.example.ptmanageremployer.domain.model.UserDto
import com.example.ptmanageremployer.domain.model.WeeklyCost
import com.example.ptmanageremployer.domain.model.conflictsWith
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

private val shiftPresets = listOf(
    "오픈 09:00–15:00" to ("09:00:00" to "15:00:00"),
    "미들 12:00–18:00" to ("12:00:00" to "18:00:00"),
    "마감 17:00–23:00" to ("17:00:00" to "23:00:00"),
)

@Composable
fun EmployerHomeScreen(
    onGoSchedule: () -> Unit,
    onGoStats: () -> Unit,
) {
    val context = LocalContext.current
    val resumeTick = rememberResumeCounter()

    var storeName by remember { mutableStateOf("매장") }
    var nowCountText by remember { mutableStateOf("—") }
    var nowNamesText by remember { mutableStateOf("") }
    var monthLaborText by remember { mutableStateOf("—") }
    var latestNotice by remember { mutableStateOf<NoticeDto?>(null) }
    var latestHandover by remember { mutableStateOf<HandoverDto?>(null) }
    var latestSwap by remember { mutableStateOf<SwapRequestDto?>(null) }
    var unreadCount by remember { mutableIntStateOf(0) }

    LaunchedEffect(resumeTick) {
        val workplaceId = AppDeps.session.workplaceId
        if (workplaceId <= 0) return@LaunchedEffect
        val today = LocalDate.now().toString()
        val yearMonth = YearMonth.now().toString()

        launch {
            runCatching { AppDeps.workplaces.getWorkplace(workplaceId) }.getOrNull()?.let {
                storeName = it.name ?: "매장"
            }
        }
        launch {
            val shifts = runCatching {
                AppDeps.shifts.getShifts(workplaceId = workplaceId, from = today, to = today)
            }.getOrNull()
            if (shifts == null) {
                nowCountText = "—"
                nowNamesText = ""
            } else {
                val now = shifts.filter { isShiftNow(it.startTime, it.endTime) }
                nowCountText = "${now.size}명"
                nowNamesText = if (now.isEmpty()) {
                    "지금 근무 중인 직원이 없어요."
                } else {
                    now.mapNotNull { it.employeeName }.joinToString(" · ")
                }
            }
        }
        launch {
            runCatching { AppDeps.payroll.getPayroll(workplaceId, yearMonth) }.getOrNull()?.let {
                monthLaborText = won(it.totalAmount)
            }
        }
        launch {
            latestNotice = runCatching {
                AppDeps.notices.getNotices(workplaceId, size = 1).content.firstOrNull()
            }.getOrNull()
        }
        launch {
            latestHandover = runCatching {
                AppDeps.handovers.getHandovers(workplaceId).maxByOrNull { it.createdAt ?: "" }
            }.getOrNull()
        }
        launch {
            latestSwap = runCatching {
                AppDeps.swaps.getSwapRequests(workplaceId, view = "pending").maxByOrNull { it.createdAt ?: "" }
            }.getOrNull()
        }
        launch {
            unreadCount = runCatching { AppDeps.notifications.getNotificationUnreadCount().count }.getOrDefault(0)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .padding(
                start = PtmDimens.ScreenPadding,
                end = PtmDimens.ScreenPadding,
                top = 28.dp,
                bottom = PtmDimens.BottomNavClearance,
            ),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(storeName, modifier = Modifier.weight(1f), fontSize = 24.sp, fontWeight = FontWeight.Bold, color = PtmColors.TextPrimary)
            IconButton(
                onClick = { context.startActivity(Intent(context, NotificationActivity::class.java)) },
                modifier = Modifier.size(PtmDimens.MinTouchTarget).background(PtmColors.White, CircleShape),
            ) {
                Box {
                    Icon(
                        imageVector = Icons.Rounded.NotificationsNone,
                        contentDescription = "알림",
                        tint = PtmColors.TextPrimary,
                        modifier = Modifier.size(26.dp),
                    )
                    if (unreadCount > 0) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .align(Alignment.TopEnd)
                                .clip(CircleShape)
                                .background(PtmColors.AccentRed),
                        )
                    }
                }
            }
        }

        // 지금 근무 중 히어로 카드
        PtmHeroCard(
            onClick = { context.startActivity(Intent(context, ShiftAttendanceActivity::class.java)) },
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("지금 근무 중", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = PtmColors.OnBrandSecondary)
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = "출근 현황",
                    tint = PtmColors.OnBrandSecondary,
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(nowCountText, fontSize = 30.sp, fontWeight = FontWeight.Bold, color = PtmColors.White)
            if (nowNamesText.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(nowNamesText, fontSize = 14.sp, color = PtmColors.OnBrandSecondary)
            }
        }

        PtmCard(
            containerColor = PtmColors.BrandLight,
            borderColor = PtmColors.BrandBorder,
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
        ) {
            PtmMenuRow("출퇴근 QR 열기", subtitle = "직원 스캔 · 매장 기기에 화면 고정", tint = PtmColors.Brand) {
                context.startActivity(Intent(context, QrDisplayActivity::class.java))
            }
        }

        // 이번 달 인건비 + 스케줄 편성 버튼
        PtmCard(onClick = onGoStats, contentPadding = PaddingValues(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text("이번 달 예상 인건비", fontSize = 13.sp, color = PtmColors.TextTertiary)
                    Spacer(Modifier.height(4.dp))
                    Text(monthLaborText, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = PtmColors.TextPrimary)
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = PtmColors.TextTertiary,
                )
            }
        }

        PtmPrimaryButton(
            text = "이번 주 근무 스케줄 편성하기",
            onClick = onGoSchedule,
            modifier = Modifier.fillMaxWidth(),
        )

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            PtmSectionHeader("매장 소식")
            PtmHomeNewsCard(
                noticeTitle = latestNotice?.title ?: stringResource(R.string.home_no_notice),
                noticeBody = latestNotice?.body.orEmpty(),
                noticeTime = relativeTime(latestNotice?.createdAt),
                onNoticeClick = { context.startActivity(Intent(context, NoticeListActivity::class.java)) },
                handoverTitle = latestHandover?.title ?: stringResource(R.string.home_no_handover),
                handoverBody = latestHandover?.content.orEmpty(),
                handoverTime = relativeTime(latestHandover?.createdAt),
                onHandoverClick = { context.startActivity(Intent(context, HandoverListActivity::class.java)) },
                swapTitle = latestSwap?.let(::shiftTitle) ?: "승인 대기 중인 대타요청이 없습니다.",
                swapBody = latestSwap?.let { it.reason ?: "사유 없음" }.orEmpty(),
                swapTime = relativeTime(latestSwap?.createdAt),
                onSwapClick = { context.startActivity(Intent(context, SwapDoneActivity::class.java)) },
            )
        }
    }
}

private fun isShiftNow(start: String?, end: String?): Boolean {
    val s = runCatching { LocalTime.parse(start) }.getOrNull() ?: return false
    val e = runCatching { LocalTime.parse(end) }.getOrNull() ?: return false
    val now = LocalTime.now()
    return if (e >= s) now >= s && now < e else now >= s || now < e
}

@Composable
fun EmployerScheduleScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val resumeTick = rememberResumeCounter()

    var anchorMonday by remember { mutableStateOf(mondayOf(LocalDate.now())) }
    var reloadTick by remember { mutableIntStateOf(0) }
    var members by remember { mutableStateOf<List<UserDto>>(emptyList()) }
    var nearbyShifts by remember { mutableStateOf<List<ShiftDto>>(emptyList()) }
    var weekShifts by remember { mutableStateOf<List<ShiftDto>>(emptyList()) }
    var showCopyConfirm by remember { mutableStateOf(false) }

    // 근무 추가 흐름 상태: 날짜 선택 → 알바 선택 → 시간 프리셋/직접입력
    var addingDate by remember { mutableStateOf<LocalDate?>(null) }
    var addingMember by remember { mutableStateOf<Pair<LocalDate, UserDto>?>(null) }
    var customTimeTarget by remember { mutableStateOf<Pair<LocalDate, UserDto>?>(null) }

    LaunchedEffect(anchorMonday, resumeTick, reloadTick) {
        val workplaceId = AppDeps.session.workplaceId
        if (workplaceId <= 0) {
            members = emptyList()
            nearbyShifts = emptyList()
            weekShifts = emptyList()
            return@LaunchedEffect
        }
        val monday = anchorMonday
        val sunday = monday.plusDays(6)
        try {
            members = runCatching { AppDeps.workplaces.getMembers(workplaceId, role = "EMPLOYEE") }.getOrDefault(emptyList())
            val nearby = AppDeps.shifts.getShifts(
                workplaceId = workplaceId,
                from = monday.minusDays(1).toString(),
                to = sunday.plusDays(1).toString(),
            )
            nearbyShifts = nearby
            weekShifts = nearby.filter { it.workDate != null && it.workDate in monday.toString()..sunday.toString() }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            context.toast(e.toUserMessage())
        }
    }

    fun costOf(shift: ShiftDto): Long {
        val wage = members.find { it.id == shift.employeeId }?.hourlyWage ?: 0
        return shift.estimatedCost(wage)
    }

    fun submitCreateShift(date: LocalDate, member: UserDto, start: String, end: String) {
        val workplaceId = AppDeps.session.workplaceId
        if (workplaceId <= 0) return
        val candidate = ShiftDto(id = -1, workDate = date.toString(), startTime = start, endTime = end)
        if (nearbyShifts.any { it.employeeId == member.id && candidate.conflictsWith(it) }) {
            context.toast("이미 편성된 근무와 시간이 겹칩니다.")
            reloadTick++
            return
        }
        scope.launch {
            try {
                AppDeps.shifts.createShift(
                    CreateShiftRequest(
                        workplaceId = workplaceId,
                        employeeId = member.id,
                        workDate = date.toString(),
                        startTime = start,
                        endTime = end,
                    ),
                )
                context.toast("${member.name ?: "알바"}님 근무를 편성했어요 (${start.take(5)}–${end.take(5)})")
                reloadTick++
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                context.toast(e.toUserMessage())
            }
        }
    }

    if (showCopyConfirm) {
        PtmConfirmDialog(
            title = "지난 주 복사",
            message = "전주(${weekRangeLabel(anchorMonday.minusDays(7))}) 편성을 이번 주로 복사할까요? 복사본은 초안으로 추가됩니다.",
            confirmText = "복사",
            onConfirm = {
                val workplaceId = AppDeps.session.workplaceId
                if (workplaceId <= 0) return@PtmConfirmDialog
                val prevMonday = anchorMonday.minusDays(7)
                scope.launch {
                    val source = runCatching {
                        AppDeps.shifts.getShifts(
                            workplaceId = workplaceId,
                            from = prevMonday.toString(),
                            to = prevMonday.plusDays(6).toString(),
                        )
                    }.getOrNull()
                    if (source.isNullOrEmpty()) {
                        context.toast("복사할 지난 주 편성이 없습니다.")
                        return@launch
                    }
                    var copied = 0
                    var skipped = 0
                    for (shift in source) {
                        val srcDate = runCatching { LocalDate.parse(shift.workDate) }.getOrNull() ?: continue
                        val empId = shift.employeeId ?: continue
                        val sTime = shift.startTime ?: continue
                        val eTime = shift.endTime ?: continue
                        try {
                            AppDeps.shifts.createShift(
                                CreateShiftRequest(workplaceId, empId, srcDate.plusDays(7).toString(), sTime, eTime),
                            )
                            copied++
                        } catch (e: Exception) {
                            if (e.isConflict()) {
                                skipped++
                            } else if (e is CancellationException) {
                                throw e
                            } else {
                                context.toast(e.toUserMessage())
                                break
                            }
                        }
                    }
                    val msg = if (skipped > 0) "${copied}건 복사 (${skipped}건 건너뜀)" else "${copied}건 복사했어요"
                    context.toast(msg)
                    reloadTick++
                }
            },
            onDismiss = { showCopyConfirm = false },
        )
    }

    // Step 1: 알바 선택 다이얼로그
    addingDate?.let { date ->
        AlertDialog(
            onDismissRequest = { addingDate = null },
            containerColor = PtmColors.White,
            title = {
                Text(
                    text = "${date.monthValue}/${date.dayOfMonth} 근무 편성 — 알바 선택",
                    fontWeight = FontWeight.Bold,
                    color = PtmColors.TextPrimary,
                )
            },
            text = {
                Column {
                    members.forEach { member ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    addingDate = null
                                    addingMember = date to member
                                }
                                .padding(vertical = 12.dp, horizontal = 8.dp),
                        ) {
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
                TextButton(onClick = { addingDate = null }) { Text("취소", color = PtmColors.TextTertiary) }
            },
        )
    }

    // Step 2: 시간 프리셋 / 직접 입력 다이얼로그
    addingMember?.let { (date, member) ->
        AlertDialog(
            onDismissRequest = { addingMember = null },
            containerColor = PtmColors.White,
            title = {
                Text(
                    text = "${member.name ?: "알바"} · 시간 선택",
                    fontWeight = FontWeight.Bold,
                    color = PtmColors.TextPrimary,
                )
            },
            text = {
                Column {
                    shiftPresets.forEach { (label, times) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    addingMember = null
                                    submitCreateShift(date, member, times.first, times.second)
                                }
                                .padding(vertical = 12.dp, horizontal = 8.dp),
                        ) {
                            Text(label, fontSize = 15.sp, color = PtmColors.TextPrimary)
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                addingMember = null
                                customTimeTarget = date to member
                            }
                            .padding(vertical = 12.dp, horizontal = 8.dp),
                    ) {
                        Text("직접 입력…", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = PtmColors.Brand)
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { addingMember = null }) { Text("취소", color = PtmColors.TextTertiary) }
            },
        )
    }

    // Step 3: 직접 시간 선택
    customTimeTarget?.let { (date, member) ->
        PtmTimeRangePickerDialog(
            onPicked = { start, end -> submitCreateShift(date, member, start, end) },
            onDismiss = { customTimeTarget = null },
        )
    }

    val draftCount = weekShifts.count { !it.published }
    val byDate = remember(weekShifts) { weekShifts.groupBy { it.workDate } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .padding(
                start = PtmDimens.ScreenPadding,
                end = PtmDimens.ScreenPadding,
                top = 28.dp,
                bottom = PtmDimens.BottomNavClearance,
            ),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("스케줄 편성", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = PtmColors.TextPrimary)
            PtmFilterChip(
                label = "오늘",
                selected = anchorMonday == mondayOf(LocalDate.now()),
                onClick = { anchorMonday = mondayOf(LocalDate.now()) },
            )
        }

        // 주 이동 + 도구 바
        PtmCard(contentPadding = PaddingValues(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = { anchorMonday = anchorMonday.minusDays(7) }) {
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "이전 주")
                }
                Text(
                    text = weekRangeLabel(anchorMonday),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = PtmColors.TextPrimary,
                )
                IconButton(onClick = { anchorMonday = anchorMonday.plusDays(7) }) {
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "다음 주")
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                PtmOutlineButton(
                    text = "지난 주 복사",
                    onClick = { showCopyConfirm = true },
                    modifier = Modifier.weight(1f),
                )
                PtmPrimaryButton(
                    text = if (draftCount > 0) "발행 ($draftCount)" else "발행",
                    enabled = draftCount > 0,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        val workplaceId = AppDeps.session.workplaceId
                        if (workplaceId <= 0) return@PtmPrimaryButton
                        scope.launch {
                            try {
                                val res = AppDeps.shifts.publishShifts(
                                    workplaceId = workplaceId,
                                    from = anchorMonday.toString(),
                                    to = anchorMonday.plusDays(6).toString(),
                                )
                                val msg = if (res.published > 0) "${res.published}건 발행했어요" else "발행할 초안이 없습니다."
                                context.toast(msg)
                                reloadTick++
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (e: Exception) {
                                context.toast(e.toUserMessage())
                            }
                        }
                    },
                )
            }
        }

        // 주간 요약
        PtmCard(containerColor = PtmColors.BrandBg, borderColor = PtmColors.BrandBorder, contentPadding = PaddingValues(18.dp)) {
            if (AppDeps.session.workplaceId <= 0) {
                Text("소속 매장이 없습니다.", fontSize = 14.sp, color = PtmColors.TextSecondary)
            } else if (weekShifts.isEmpty()) {
                Text("이번 주 편성이 없습니다.", fontSize = 14.sp, color = PtmColors.TextSecondary)
            } else {
                val totalHours = weekShifts.sumOf { shiftHours(it.startTime, it.endTime) }
                val totalCost = weekShifts.sumOf { costOf(it) }
                Text(
                    text = "이번 주 · 총 ${hoursLabel(totalHours)} · 예상 ${won(totalCost)}",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = PtmColors.Brand,
                )
                val byEmp = weekShifts.groupBy { it.employeeId }
                    .map { (id, list) ->
                        val name = list.first().employeeName ?: "직원 #$id"
                        val hours = list.sumOf { shiftHours(it.startTime, it.endTime) }
                        Triple(name, hours, list.sumOf { costOf(it) })
                    }
                    .sortedByDescending { it.second }
                Spacer(Modifier.height(6.dp))
                byEmp.forEach { (name, hours, cost) ->
                    Text(
                        text = "$name · ${hoursLabel(hours)} · ${won(cost)}",
                        fontSize = 12.sp,
                        color = PtmColors.TextSecondary,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
        }

        // 월~일 7개 요일 블록
        for (i in 0..6) {
            val date = anchorMonday.plusDays(i.toLong())
            val dow = date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.KOREAN)
            val titleColor = when (date.dayOfWeek) {
                DayOfWeek.SUNDAY -> PtmColors.AccentRed
                DayOfWeek.SATURDAY -> PtmColors.TextSecondary
                else -> PtmColors.TextPrimary
            }
            val dayShifts = byDate[date.toString()].orEmpty().sortedBy { it.startTime }
            val dayHours = dayShifts.sumOf { shiftHours(it.startTime, it.endTime) }
            val dayCost = dayShifts.sumOf { costOf(it) }

            PtmCard(contentPadding = PaddingValues(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = "$dow ${date.monthValue}/${date.dayOfMonth}",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = titleColor,
                        )
                        if (dayShifts.isNotEmpty()) {
                            Text(
                                text = "${hoursLabel(dayHours)} · ${won(dayCost)}",
                                fontSize = 12.sp,
                                color = PtmColors.TextTertiary,
                            )
                        }
                    }
                    TextButton(
                        onClick = {
                            if (AppDeps.session.workplaceId <= 0) {
                                context.toast("소속 매장이 없습니다.")
                            } else if (members.isEmpty()) {
                                context.toast("편성할 알바가 없습니다.")
                            } else {
                                addingDate = date
                            }
                        },
                    ) {
                        Text("+ 추가", color = PtmColors.Brand, fontWeight = FontWeight.Bold)
                    }
                }
                if (dayShifts.isEmpty()) {
                    Text(
                        text = "편성된 근무가 없습니다.",
                        fontSize = 13.sp,
                        color = PtmColors.TextTertiary,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                } else {
                    Spacer(Modifier.height(8.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        dayShifts.forEach { shift ->
                            val checkedIn = shift.checkedInAt != null
                            val (badgeLabel, badgeBg, badgeFg) = when {
                                !shift.published -> Triple("초안", PtmColors.Divider, PtmColors.TextSecondary)
                                checkedIn -> Triple("출근", PtmColors.CatHandoverBg, PtmColors.CatHandover)
                                else -> Triple("예정", PtmColors.BrandBg, PtmColors.Brand)
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (shift.published) PtmColors.BrandBg else PtmColors.SurfaceGray)
                                    .clickable {
                                        context.startActivity(
                                            Intent(context, ShiftDetailActivity::class.java)
                                                .putExtra(Extras.SHIFT_ID, shift.id),
                                        )
                                    }
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column {
                                    Text(
                                        text = shiftTimeRange(shift.startTime, shift.endTime),
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = PtmColors.TextPrimary,
                                    )
                                    Text(
                                        text = shift.employeeName ?: "직원 #${shift.employeeId}",
                                        fontSize = 13.sp,
                                        color = PtmColors.TextSecondary,
                                    )
                                }
                                PtmBadge(badgeLabel, badgeBg, badgeFg)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun EmployerCommunicationScreen() {
    val context = LocalContext.current
    val resumeTick = rememberResumeCounter()
    var latestNotice by remember { mutableStateOf<NoticeDto?>(null) }
    var latestHandover by remember { mutableStateOf<HandoverDto?>(null) }
    var withApplicant by remember { mutableStateOf<Pair<SwapRequestDto, Int>?>(null) }
    var withoutApplicant by remember { mutableStateOf<SwapRequestDto?>(null) }
    var loaded by remember { mutableStateOf(false) }

    LaunchedEffect(resumeTick) {
        val workplaceId = AppDeps.session.workplaceId
        if (workplaceId <= 0) {
            loaded = true
            return@LaunchedEffect
        }
        launch {
            latestNotice = runCatching {
                AppDeps.notices.getNotices(workplaceId, page = 0, size = 50).content.firstOrNull()
            }.getOrNull()
        }
        launch {
            latestHandover = runCatching { AppDeps.handovers.getHandovers(workplaceId, null).firstOrNull() }.getOrNull()
        }
        launch {
            runCatching {
                val pending = AppDeps.swaps.getSwapRequests(workplaceId, view = "pending")
                var foundWith: Pair<SwapRequestDto, Int>? = null
                var foundWithout: SwapRequestDto? = null
                for (req in pending) {
                    if (foundWith != null && foundWithout != null) break
                    val count = runCatching { AppDeps.swaps.getSwapApplications(req.id).size }.getOrDefault(0)
                    if (count > 0) {
                        if (foundWith == null) foundWith = req to count
                    } else if (foundWithout == null) {
                        foundWithout = req
                    }
                }
                withApplicant = foundWith
                withoutApplicant = foundWithout
            }
            loaded = true
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .padding(
                start = PtmDimens.ScreenPadding,
                end = PtmDimens.ScreenPadding,
                top = 28.dp,
                bottom = PtmDimens.BottomNavClearance,
            ),
        verticalArrangement = Arrangement.spacedBy(22.dp),
    ) {
        Text("소통", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = PtmColors.TextPrimary)

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            PtmSectionHeader(
                title = "공지사항",
                actionLabel = "전체 보기",
                onActionClick = { context.startActivity(Intent(context, NoticeListActivity::class.java)) },
            )
            val notice = latestNotice
            if (notice != null) {
                PtmNoticeCard(
                    notice = notice,
                    preview = true,
                    onClick = {
                        context.startActivity(
                            Intent(context, NoticeDetailActivity::class.java).putExtra(Extras.NOTICE_ID, notice.id),
                        )
                    },
                )
            } else {
                PtmEmptyState(stringResource(R.string.home_no_notice))
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            PtmSectionHeader(
                title = "인수인계",
                actionLabel = "전체 보기",
                onActionClick = { context.startActivity(Intent(context, HandoverListActivity::class.java)) },
            )
            val handover = latestHandover
            if (handover != null) {
                PtmHandoverCard(
                    note = handover,
                    preview = true,
                    onClick = { context.startActivity(Intent(context, HandoverListActivity::class.java)) },
                )
            } else {
                PtmEmptyState(stringResource(R.string.home_no_handover))
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            PtmSectionHeader(
                title = "대타요청",
                actionLabel = "전체 보기",
                onActionClick = { context.startActivity(Intent(context, SwapDoneActivity::class.java)) },
            )
            if (withApplicant == null && withoutApplicant == null && loaded) {
                PtmEmptyState(stringResource(R.string.communication_swap_empty))
            } else {
                withApplicant?.let { (req, count) ->
                    Text("지원자가 있는 대타요청", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = PtmColors.CatSwap)
                    PtmSwapCard(
                        title = "대타요청 #${req.id}",
                        subtitle = req.reason ?: "사유 없음",
                        badge = { PtmBadge("지원자 ${count}명 →", PtmColors.BrandChip, PtmColors.Brand) },
                        onClick = {
                            context.startActivity(
                                Intent(context, SubApprovalActivity::class.java)
                                    .putExtra(Extras.SWAP_REQUEST_ID, req.id),
                            )
                        },
                    )
                }
                withoutApplicant?.let { req ->
                    Text("지원자가 없는 대타요청", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = PtmColors.CatSwap)
                    PtmSwapCard(
                        title = "대타요청 #${req.id}",
                        subtitle = req.reason ?: "사유 없음",
                        badge = { PtmBadge("지원자 없음", PtmColors.SurfaceGray, PtmColors.TextTertiary) },
                        onClick = {
                            context.startActivity(
                                Intent(context, SubApprovalActivity::class.java)
                                    .putExtra(Extras.SWAP_REQUEST_ID, req.id),
                            )
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun LaborBudgetCard(report: PayrollSummary) {
    val actual = report.actualAmount ?: return
    val context = LocalContext.current
    val key = "${AppDeps.session.userId}.${report.workplaceId}.${report.yearMonth}"
    val prefs = remember { context.getSharedPreferences("labor_budget", android.content.Context.MODE_PRIVATE) }
    var budget by remember(key) { mutableStateOf(prefs.getString("$key.budget", "").orEmpty()) }
    var sales by remember(key) { mutableStateOf(prefs.getString("$key.sales", "").orEmpty()) }
    var editing by remember(key) { mutableStateOf(false) }

    PtmCard(modifier = Modifier.fillMaxWidth()) {
        PtmSectionHeader("인건비 예산")
        Spacer(Modifier.height(10.dp))
        Text("출퇴근 완료  ${won(actual)}")
        Text("미완료 편성  ${won(report.totalAmount - actual)}")
        Spacer(Modifier.height(10.dp))
        val target = budget.toLongOrNull()
        if (target != null) {
            val balance = target - report.totalAmount
            Text("월 예산  ${won(target)}")
            if (target > 0) Text("예상 집행률 %.1f%%".format(report.totalAmount * 100.0 / target))
            Text(when {
                balance < 0 -> "예산 초과 예상  ${won(-balance)}"
                balance > 0 -> "예산 잔액 예상  ${won(balance)}"
                else -> "예산과 예상 인건비가 같습니다"
            }, fontWeight = FontWeight.Bold)
        }
        sales.toLongOrNull()?.let { revenue ->
            Text("누적 매출  ${won(revenue)}")
            val ratio = report.laborPercent(revenue)?.let { "%.1f%%".format(it) } ?: "—"
            Text("인건비율(완료분 기준)  $ratio", fontWeight = FontWeight.Bold)
        }
        TextButton(onClick = { editing = true }) { Text("예산·매출 입력", color = PtmColors.Brand) }
    }

    if (editing) {
        var nextBudget by remember { mutableStateOf(budget) }
        var nextSales by remember { mutableStateOf(sales) }
        val keyboard = KeyboardOptions(keyboardType = KeyboardType.Number)
        val valid = listOf(nextBudget, nextSales).all { value ->
            value.isEmpty() || (value.all { it in '0'..'9' } && value.toLongOrNull() != null)
        }
        AlertDialog(
            onDismissRequest = { editing = false },
            title = { Text("${report.yearMonth} 예산·매출") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    PtmTextField(nextBudget, { nextBudget = it }, "월 인건비 예산(원)", keyboardOptions = keyboard)
                    PtmTextField(nextSales, { nextSales = it }, "출퇴근 완료분과 같은 기간의 누적 매출(원)", keyboardOptions = keyboard)
                    Text(if (valid) "기기에 저장한 후 서버에 저장할 수 있습니다. 비워서 저장하면 해당 값이 지워집니다." else "원 단위의 유효한 숫자를 입력하세요.")
                }
            },
            confirmButton = {
                TextButton(enabled = valid, onClick = {
                    prefs.edit { putString("$key.budget", nextBudget).putString("$key.sales", nextSales) }
                    budget = nextBudget
                    sales = nextSales
                    editing = false
                }) { Text("저장") }
            },
            dismissButton = { TextButton(onClick = { editing = false }) { Text("취소") } },
        )
    }
}

@Composable
fun EmployerStatsScreen() {
    val context = LocalContext.current
    val resumeTick = rememberResumeCounter()
    var reloadTick by remember { mutableIntStateOf(0) }
    var selectedMonth by remember { mutableStateOf(YearMonth.now()) }
    var showMonthPicker by remember { mutableStateOf(false) }
    var payroll by remember(selectedMonth) { mutableStateOf<PayrollSummary?>(null) }
    var weeks by remember(selectedMonth) { mutableStateOf<List<WeeklyCost>>(emptyList()) }

    val wageEditLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            reloadTick++
        }
    }

    LaunchedEffect(selectedMonth, resumeTick, reloadTick) {
        val workplaceId = AppDeps.session.workplaceId
        if (workplaceId <= 0) return@LaunchedEffect
        val ym = selectedMonth.toString()
        launch {
            payroll = runCatching { AppDeps.payroll.getPayroll(workplaceId, ym) }.getOrNull()
        }
        launch {
            weeks = runCatching { AppDeps.payroll.getWeeklyPayroll(workplaceId, ym).weeks }.getOrDefault(emptyList())
        }
    }

    if (showMonthPicker) {
        PtmMonthPickerDialog(
            onPicked = { selectedMonth = it },
            onDismiss = { showMonthPicker = false },
        )
    }

    val activeWeek = if (selectedMonth == YearMonth.now()) weekBucketIndex(LocalDate.now()) else -1

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .padding(
                start = PtmDimens.ScreenPadding,
                end = PtmDimens.ScreenPadding,
                top = 28.dp,
                bottom = PtmDimens.BottomNavClearance,
            ),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("급여", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = PtmColors.TextPrimary)
            PtmFilterChip(
                label = "${selectedMonth.monthValue}월 ▾",
                selected = true,
                onClick = { showMonthPicker = true },
            )
        }

        PtmHeroCard(
            onClick = { context.startActivity(Intent(context, LaborCostActivity::class.java).putExtra(Extras.YEAR_MONTH, selectedMonth.toString())) },
        ) {
            Text("${selectedMonth.monthValue}월 예상 인건비", fontSize = 14.sp, color = PtmColors.OnBrandSecondary)
            Spacer(Modifier.height(6.dp))
            Text(
                text = payroll?.let { won(it.totalAmount) } ?: "—",
                fontSize = 30.sp,
                fontWeight = FontWeight.Bold,
                color = PtmColors.White,
            )
            Spacer(Modifier.height(4.dp))
            Text("출퇴근 완료분과 미완료 편성분(초안 포함)", fontSize = 13.sp, color = PtmColors.OnBrandSecondary)
        }

        payroll?.let { report ->
            if (report.yearMonth == selectedMonth.toString() && report.workplaceId == AppDeps.session.workplaceId) {
                key(selectedMonth, report.workplaceId, AppDeps.session.userId) {
                    var generation by remember { mutableStateOf(0) }
                    var operation by rememberSaveable { mutableIntStateOf(-1) }
                    key(generation) {
                        OperationsCard(report, selectedMonth, operation) { operation = it }
                        LaborBudgetCard(report)
                    }
                    PlanTools(report, selectedMonth) { generation++ }
                }
            }
        }

        PtmWeeklyBarChart(weeks = weeks, activeWeek = activeWeek)

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            PtmSectionHeader("직원별 인건비 (탭하여 시급 수정)")
            val items = payroll?.items.orEmpty()
            if (items.isEmpty()) {
                PtmEmptyState("해당 월 인건비 내역이 없습니다.")
            } else {
                items.forEach { item: PayrollItem ->
                    PtmPayrollRowCard(
                        item = item,
                        onClick = item.employeeId?.let { empId ->
                            {
                                val intent = Intent(context, WageEditActivity::class.java)
                                    .putExtra(WageEditActivity.EXTRA_EMPLOYEE_ID, empId)
                                    .putExtra(WageEditActivity.EXTRA_EMPLOYEE_NAME, item.employeeName)
                                    .putExtra(WageEditActivity.EXTRA_HOURLY_WAGE, item.hourlyWage ?: 0)
                                    .putExtra(WageEditActivity.EXTRA_WORKED_MINUTES, item.workedMinutes ?: 0)
                                wageEditLauncher.launch(intent)
                            }
                        },
                    )
                }
            }
        }
    }
}

@Composable
fun EmployerMyScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val resumeTick = rememberResumeCounter()

    var weekCost by remember { mutableLongStateOf(0L) }
    var staffCount by remember { mutableIntStateOf(0) }
    var shiftsCount by remember { mutableIntStateOf(0) }
    var notifSetting by remember { mutableStateOf<NotificationSettingDto?>(null) }

    LaunchedEffect(resumeTick) {
        val workplaceId = AppDeps.session.workplaceId
        if (workplaceId <= 0) return@LaunchedEffect
        val today = LocalDate.now()
        val yearMonth = YearMonth.from(today).toString()
        val thisWeek = weekBucketIndex(today) + 1
        val monday = mondayOf(today)
        val sunday = monday.plusDays(6)

        launch {
            weekCost = runCatching {
                AppDeps.payroll.getWeeklyPayroll(workplaceId, yearMonth)
                    .weeks.firstOrNull { it.week == thisWeek }?.amount ?: 0L
            }.getOrDefault(0L)
        }
        launch {
            staffCount = runCatching {
                AppDeps.workplaces.getMembers(workplaceId, role = "EMPLOYEE").size
            }.getOrDefault(0)
        }
        launch {
            shiftsCount = runCatching {
                AppDeps.shifts.getShifts(workplaceId, from = monday.toString(), to = sunday.toString()).size
            }.getOrDefault(0)
        }
    }

    notifSetting?.let { current ->
        PtmNotificationSettingDialog(
            setting = current,
            onSave = { update ->
                scope.launch {
                    try {
                        AppDeps.notifications.updateNotificationSetting(update)
                        context.toast("알림 설정을 저장했어요")
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (e: Exception) {
                        context.toast(e.toUserMessage())
                    }
                }
            },
            onDismiss = { notifSetting = null },
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .padding(
                start = PtmDimens.ScreenPadding,
                end = PtmDimens.ScreenPadding,
                top = 28.dp,
                bottom = PtmDimens.BottomNavClearance,
            ),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Text("내 정보", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = PtmColors.TextPrimary)

        PtmCard {
            Text(
                text = "${AppDeps.session.name ?: "사장"}님",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = PtmColors.TextPrimary,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = AppDeps.session.email ?: "사장",
                fontSize = 14.sp,
                color = PtmColors.TextTertiary,
            )
            Spacer(Modifier.height(16.dp))
            HorizontalDivider(color = PtmColors.Divider)
            Spacer(Modifier.height(14.dp))
            Row(modifier = Modifier.fillMaxWidth()) {
                PtmStatColumn("이번 주 인건비", won(weekCost))
                PtmStatColumn("알바 수", "${staffCount}명")
                PtmStatColumn("이번 주 근무", "${shiftsCount}건")
            }
        }

        PtmCard(contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp)) {
            PtmMenuRow("출퇴근 QR 열기", subtitle = "직원 스캔 · 매장 기기에 화면 고정") {
                context.startActivity(Intent(context, QrDisplayActivity::class.java))
            }
            HorizontalDivider(color = PtmColors.Divider)
            PtmMenuRow("매장 멤버 관리", subtitle = "초대코드 · 가입 승인 · 멤버 내보내기") {
                context.startActivity(Intent(context, MembersActivity::class.java))
            }
            HorizontalDivider(color = PtmColors.Divider)
            PtmMenuRow("프로필 수정") {
                context.startActivity(Intent(context, ProfileEditActivity::class.java))
            }
            HorizontalDivider(color = PtmColors.Divider)
            PtmMenuRow("알림 설정") {
                scope.launch {
                    val setting = runCatching { AppDeps.notifications.getNotificationSetting() }.getOrNull()
                    if (setting == null) {
                        context.toast("알림 설정을 불러오지 못했습니다.")
                    } else {
                        notifSetting = setting
                    }
                }
            }
            HorizontalDivider(color = PtmColors.Divider)
            PtmMenuRow("로그아웃", tint = PtmColors.AccentRed) {
                scope.launch { performLogout(context) }
            }
        }
    }
}
