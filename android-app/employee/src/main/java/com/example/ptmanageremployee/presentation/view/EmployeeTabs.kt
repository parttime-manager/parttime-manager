package com.example.ptmanageremployee.presentation.view

import com.example.ptmanageremployee.data.Network
import android.content.Intent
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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ptmanageremployee.R
import com.example.ptmanageremployee.data.Extras
import com.example.ptmanageremployee.data.TokenStore
import com.example.ptmanageremployee.data.durationLabel
import com.example.ptmanageremployee.data.estimatedCost
import com.example.ptmanageremployee.data.mondayOf
import com.example.ptmanageremployee.data.relativeTime
import com.example.ptmanageremployee.data.scheduleDateLabel
import com.example.ptmanageremployee.data.shiftMinutes
import com.example.ptmanageremployee.data.shiftTimeRange
import com.example.ptmanageremployee.data.shiftTitle
import com.example.ptmanageremployee.data.toUserMessage
import com.example.ptmanageremployee.data.weekBucketIndex
import com.example.ptmanageremployee.data.weekRangeLabel
import com.example.ptmanageremployee.data.won
import com.example.ptmanageremployee.domain.model.HandoverDto
import com.example.ptmanageremployee.domain.model.MyPayrollSummary
import com.example.ptmanageremployee.domain.model.NoticeDto
import com.example.ptmanageremployee.domain.model.NotificationSettingDto
import com.example.ptmanageremployee.domain.model.ShiftDto
import com.example.ptmanageremployee.domain.model.SwapRequestDto
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun EmployeeHomeScreen(
    onGoSchedule: () -> Unit,
) {
    val context = LocalContext.current
    val resumeTick = rememberResumeCounter()

    var todayShift by remember { mutableStateOf<ShiftDto?>(null) }
    var weekSummary by remember { mutableStateOf("—") }
    var pendingAppsCount by remember { mutableIntStateOf(0) }
    var latestNotice by remember { mutableStateOf<NoticeDto?>(null) }
    var latestHandover by remember { mutableStateOf<HandoverDto?>(null) }
    var latestSwap by remember { mutableStateOf<SwapRequestDto?>(null) }
    var unreadCount by remember { mutableIntStateOf(0) }

    LaunchedEffect(resumeTick) {
        val today = LocalDate.now()
        val workplaceId = TokenStore.workplaceId
        launch {
            runCatching {
                val shifts = Network.api.getShifts(employeeId = "me", from = today.toString(), to = today.toString())
                todayShift = shifts.firstOrNull { it.checkedOutAt == null } ?: shifts.firstOrNull()
            }
        }
        launch {
            val monday = mondayOf(today)
            val sunday = monday.plusDays(6)
            val shifts = runCatching {
                Network.api.getShifts(employeeId = "me", from = monday.toString(), to = sunday.toString())
            }.getOrNull()
            weekSummary = if (shifts == null) {
                "—"
            } else {
                val minutes = shifts.sumOf { shiftMinutes(it.startTime, it.endTime) }
                "근무 ${shifts.size}건 · ${durationLabel(minutes)}"
            }
        }
        launch {
            pendingAppsCount = runCatching {
                Network.api.getMySwapApplications(status = "PENDING").size
            }.getOrDefault(0)
        }
        if (workplaceId > 0) {
            launch {
                latestNotice = runCatching {
                    Network.api.getNotices(workplaceId, size = 1).content.firstOrNull()
                }.getOrNull()
            }
            launch {
                latestHandover = runCatching {
                    Network.api.getHandovers(workplaceId).maxByOrNull { it.createdAt ?: "" }
                }.getOrNull()
            }
            launch {
                latestSwap = runCatching {
                    Network.api.getSwapRequests(workplaceId = workplaceId, view = "open")
                        .maxByOrNull { it.createdAt ?: "" }
                }.getOrNull()
            }
        }
        launch {
            unreadCount = runCatching { Network.api.getNotificationUnreadCount().count }.getOrDefault(0)
        }
    }

    val action = homeShiftAction(
        hasShift = todayShift != null,
        checkedIn = todayShift?.checkedInAt != null,
        checkedOut = todayShift?.checkedOutAt != null,
    )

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
            Text(
                text = stringResource(
                    R.string.home_greeting,
                    TokenStore.name ?: stringResource(R.string.home_default_user),
                ),
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                color = PtmColors.TextPrimary,
            )
            IconButton(
                onClick = { context.startActivity(Intent(context, NotificationActivity::class.java)) },
                modifier = Modifier.size(PtmDimens.MinTouchTarget),
            ) {
                Box {
                    Icon(
                        imageVector = Icons.Rounded.NotificationsNone,
                        contentDescription = stringResource(R.string.home_bell_desc),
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

        // 오늘 근무 히어로 카드
        PtmHeroCard(
            onClick = {
                val shift = todayShift
                if (shift != null) {
                    context.startActivity(
                        Intent(context, ShiftDetailActivity::class.java).putExtra(Extras.SHIFT_ID, shift.id),
                    )
                } else {
                    onGoSchedule()
                }
            },
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (todayShift == null) {
                        stringResource(R.string.home_no_shift_label)
                    } else {
                        stringResource(R.string.home_today_shift)
                    },
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = PtmColors.OnBrandSecondary,
                )
                if (todayShift != null) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = stringResource(R.string.home_detail_view),
                        tint = PtmColors.OnBrandSecondary,
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = todayShift?.let { shiftTimeRange(it.startTime, it.endTime) }
                    ?: stringResource(R.string.home_no_shift_time),
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
                color = PtmColors.White,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = when {
                    todayShift == null -> stringResource(R.string.home_no_shift_desc)
                    todayShift?.checkedOutAt != null -> stringResource(R.string.home_shift_done)
                    todayShift?.checkedInAt != null -> stringResource(R.string.home_checkin_done)
                    else -> stringResource(R.string.home_before_checkin)
                },
                fontSize = 14.sp,
                color = PtmColors.OnBrandSecondary,
            )
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = {
                    val shiftId = todayShift?.id ?: -1L
                    when (action) {
                        HomeShiftAction.SCHEDULE -> onGoSchedule()
                        HomeShiftAction.DETAIL -> context.startActivity(
                            Intent(context, ShiftDetailActivity::class.java).putExtra(Extras.SHIFT_ID, shiftId),
                        )
                        HomeShiftAction.CHECK_IN, HomeShiftAction.CHECK_OUT -> context.startActivity(
                            Intent(context, CheckInActivity::class.java).putExtra(Extras.SHIFT_ID, shiftId),
                        )
                    }
                },
                shape = RoundedCornerShape(PtmDimens.ControlRadius),
                colors = ButtonDefaults.buttonColors(
                    containerColor = PtmColors.White,
                    contentColor = PtmColors.Brand,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(PtmDimens.PrimaryButtonHeight),
            ) {
                Text(
                    text = stringResource(
                        when (action) {
                            HomeShiftAction.SCHEDULE -> R.string.home_schedule_action
                            HomeShiftAction.CHECK_IN -> R.string.home_checkin_action
                            HomeShiftAction.CHECK_OUT -> R.string.home_checkout_action
                            HomeShiftAction.DETAIL -> R.string.home_shift_detail_action
                        },
                    ),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        // 이번 주 요약
        PtmCard(onClick = onGoSchedule, contentPadding = PaddingValues(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text("이번 주 근무", fontSize = 13.sp, color = PtmColors.TextTertiary)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = weekSummary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = PtmColors.TextPrimary,
                    )
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = PtmColors.TextTertiary,
                )
            }
        }

        if (pendingAppsCount > 0) {
            PtmCard(
                containerColor = PtmColors.WarnBg,
                borderColor = PtmColors.WarnBorder,
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
                onClick = { context.startActivity(Intent(context, SwapListActivity::class.java)) },
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "대타 지원 ${pendingAppsCount}건 대기 중",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = PtmColors.WarnOrange,
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = PtmColors.WarnOrange,
                    )
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            PtmSectionHeader("매장 소식")
            PtmHomeNewsCard(
                noticeTitle = latestNotice?.let { it.title ?: stringResource(R.string.common_no_title) }
                    ?: stringResource(R.string.home_no_notice),
                noticeBody = latestNotice?.body.orEmpty(),
                noticeTime = relativeTime(latestNotice?.createdAt),
                onNoticeClick = { context.startActivity(Intent(context, NoticeListActivity::class.java)) },
                handoverTitle = latestHandover?.let { it.title ?: stringResource(R.string.common_no_title) }
                    ?: stringResource(R.string.home_no_handover),
                handoverBody = latestHandover?.content.orEmpty(),
                handoverTime = relativeTime(latestHandover?.createdAt),
                onHandoverClick = { context.startActivity(Intent(context, HandoverListActivity::class.java)) },
                swapTitle = latestSwap?.let(::shiftTitle) ?: stringResource(R.string.home_no_swap_request),
                swapBody = latestSwap?.let { it.reason ?: stringResource(R.string.home_no_reason) }.orEmpty(),
                swapTime = relativeTime(latestSwap?.createdAt),
                onSwapClick = { context.startActivity(Intent(context, SwapListActivity::class.java)) },
            )
        }
    }
}

@Composable
fun EmployeeScheduleScreen() {
    val context = LocalContext.current
    val resumeTick = rememberResumeCounter()
    var anchorMonday by remember { mutableStateOf(mondayOf(LocalDate.now())) }
    var selectedDate by remember { mutableStateOf(LocalDate.now()) }
    var dayShift by remember { mutableStateOf<ShiftDto?>(null) }
    var loaded by remember { mutableStateOf(false) }

    LaunchedEffect(selectedDate, resumeTick) {
        val dateStr = selectedDate.toString()
        try {
            dayShift = Network.api.getShifts(employeeId = "me", from = dateStr, to = dateStr)
                .minWithOrNull(compareBy { it.startTime })
            loaded = true
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (e: Exception) {
            context.toast(e.toUserMessage())
            loaded = true
        }
    }

    fun shiftWeek(days: Long) {
        val offset = (selectedDate.dayOfWeek.value - DayOfWeek.MONDAY.value).toLong()
        anchorMonday = anchorMonday.plusDays(days)
        selectedDate = anchorMonday.plusDays(offset)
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
            Text("스케줄", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = PtmColors.TextPrimary)
            PtmFilterChip(
                label = "오늘",
                selected = selectedDate == LocalDate.now(),
                onClick = {
                    val now = LocalDate.now()
                    anchorMonday = mondayOf(now)
                    selectedDate = now
                },
            )
        }

        PtmCard(contentPadding = PaddingValues(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = { shiftWeek(-7) }) {
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "이전 주")
                }
                Text(
                    text = weekRangeLabel(anchorMonday),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = PtmColors.TextPrimary,
                )
                IconButton(onClick = { shiftWeek(7) }) {
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "다음 주")
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                for (i in 0..6) {
                    val date = anchorMonday.plusDays(i.toLong())
                    val selected = date == selectedDate
                    val dow = date.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.KOREAN)
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (selected) PtmColors.Brand else androidx.compose.ui.graphics.Color.Transparent)
                            .clickable { selectedDate = date }
                            .padding(vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = dow,
                            fontSize = 11.sp,
                            color = if (selected) PtmColors.OnBrandSecondary else PtmColors.TextTertiary,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = date.dayOfMonth.toString(),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (selected) PtmColors.White else PtmColors.TextPrimary,
                        )
                    }
                }
            }
        }

        PtmSectionHeader(scheduleDateLabel(selectedDate))

        val shift = dayShift
        if (shift != null) {
            val checkedIn = shift.checkedInAt != null
            PtmCard(
                onClick = {
                    context.startActivity(
                        Intent(context, ShiftDetailActivity::class.java).putExtra(Extras.SHIFT_ID, shift.id),
                    )
                },
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = shiftTimeRange(shift.startTime, shift.endTime),
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = PtmColors.TextPrimary,
                        )
                        Spacer(Modifier.height(6.dp))
                        PtmBadge(
                            text = if (checkedIn) "출근 완료" else "출근 전",
                            backgroundColor = if (checkedIn) PtmColors.CatHandoverBg else PtmColors.WarnBg,
                            contentColor = if (checkedIn) PtmColors.CatHandover else PtmColors.WarnOrange,
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = PtmColors.TextTertiary,
                    )
                }
            }
        } else if (loaded) {
            PtmEmptyState("선택한 날짜에 예정된 근무가 없습니다.")
        }
    }
}

@Composable
fun EmployeeCommunicationScreen() {
    val context = LocalContext.current
    val resumeTick = rememberResumeCounter()
    var latestNotice by remember { mutableStateOf<NoticeDto?>(null) }
    var latestHandover by remember { mutableStateOf<HandoverDto?>(null) }
    var openSwap by remember { mutableStateOf<SwapRequestDto?>(null) }
    var mySwap by remember { mutableStateOf<SwapRequestDto?>(null) }
    var loaded by remember { mutableStateOf(false) }

    LaunchedEffect(resumeTick) {
        val workplaceId = TokenStore.workplaceId
        if (workplaceId <= 0) {
            loaded = true
            return@LaunchedEffect
        }
        launch {
            runCatching {
                latestNotice = Network.api.getNotices(workplaceId, page = 0, size = 50).content.firstOrNull()
                runCatching { Network.api.markNoticesRead() }
            }
        }
        launch {
            runCatching {
                latestHandover = Network.api.getHandovers(workplaceId, null).firstOrNull()
            }
        }
        launch {
            runCatching {
                openSwap = Network.api.getSwapRequests(workplaceId, view = "open").firstOrNull()
                mySwap = Network.api.getSwapRequests(workplaceId, view = "mine").firstOrNull()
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
                onActionClick = { context.startActivity(Intent(context, SwapListActivity::class.java)) },
            )
            if (openSwap == null && mySwap == null && loaded) {
                PtmEmptyState(stringResource(R.string.communication_swap_empty))
            } else {
                openSwap?.let { req ->
                    Text(
                        text = "다른 직원의 대타요청",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = PtmColors.CatSwap,
                    )
                    PtmSwapCard(
                        title = shiftTitle(req),
                        subtitle = req.reason ?: "사유 없음",
                        badge = { PtmSwapStatusBadge(status = "PENDING", overrideLabel = "지원 가능") },
                        onClick = {
                            context.startActivity(
                                Intent(context, SwapDetailActivity::class.java)
                                    .putExtra(Extras.SWAP_REQUEST_ID, req.id),
                            )
                        },
                    )
                }
                mySwap?.let { req ->
                    Text(
                        text = "내가 신청한 대타요청",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = PtmColors.CatSwap,
                    )
                    PtmSwapCard(
                        title = shiftTitle(req),
                        subtitle = req.reason ?: "사유 없음",
                        badge = { PtmSwapStatusBadge(status = req.status) },
                        onClick = {
                            context.startActivity(
                                Intent(context, SwapDetailActivity::class.java)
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
fun EmployeeStatsScreen() {
    val resumeTick = rememberResumeCounter()
    var selectedMonth by remember { mutableStateOf(YearMonth.now()) }
    var showMonthPicker by remember { mutableStateOf(false) }
    var summary by remember { mutableStateOf<MyPayrollSummary?>(null) }

    LaunchedEffect(selectedMonth, resumeTick) {
        summary = runCatching { Network.api.getMyPayroll(selectedMonth.toString()) }.getOrNull()
    }

    if (showMonthPicker) {
        PtmMonthPickerDialog(
            onPicked = { selectedMonth = it },
            onDismiss = { showMonthPicker = false },
        )
    }

    val activeWeek = if (selectedMonth == YearMonth.now()) weekBucketIndex(LocalDate.now()) else -1
    val pay = summary
    val hoursText = durationLabel(pay?.workedMinutes ?: 0L)
    val wage = pay?.hourlyWage ?: 0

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

        PtmHeroCard {
            Text(
                text = "${selectedMonth.monthValue}월 급여",
                fontSize = 14.sp,
                color = PtmColors.OnBrandSecondary,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = won(pay?.amount ?: 0L),
                fontSize = 30.sp,
                fontWeight = FontWeight.Bold,
                color = PtmColors.White,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "$hoursText 근무 · 현재 시급 ${won(wage.toLong())}",
                fontSize = 13.sp,
                color = PtmColors.OnBrandSecondary,
            )
        }

        PtmCard {
            Row(modifier = Modifier.fillMaxWidth()) {
                PtmStatColumn("총 근무 시간", hoursText)
                PtmStatColumn("현재 시급", won(wage.toLong()))
            }
        }

        PtmWeeklyBarChart(
            weeks = pay?.weeks.orEmpty(),
            activeWeek = activeWeek,
        )
    }
}

@Composable
fun EmployeeMyScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val resumeTick = rememberResumeCounter()

    var workplaceName by remember { mutableStateOf<String?>(null) }
    var shiftsCount by remember { mutableIntStateOf(0) }
    var checkInCount by remember { mutableIntStateOf(0) }
    var estimatedPay by remember { mutableLongStateOf(0L) }
    var notifSetting by remember { mutableStateOf<NotificationSettingDto?>(null) }

    LaunchedEffect(resumeTick) {
        val workplaceId = TokenStore.workplaceId
        if (workplaceId > 0) {
            launch {
                workplaceName = runCatching { Network.api.getWorkplace(workplaceId).name }.getOrNull()
            }
        }
        launch {
            val today = LocalDate.now()
            val monday = mondayOf(today)
            val sunday = monday.plusDays(6)
            val shifts = runCatching {
                Network.api.getShifts(employeeId = "me", from = monday.toString(), to = sunday.toString())
            }.getOrNull() ?: return@launch
            val wage = runCatching { Network.api.getMyPayroll(YearMonth.from(today).toString()).hourlyWage }.getOrDefault(0)
            shiftsCount = shifts.size
            checkInCount = shifts.count { it.checkedInAt != null }
            estimatedPay = shifts.sumOf { it.estimatedCost(wage) }
        }
    }

    notifSetting?.let { current ->
        PtmNotificationSettingDialog(
            setting = current,
            onSave = { update ->
                scope.launch {
                    try {
                        Network.api.updateNotificationSetting(update)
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
                text = "${TokenStore.name ?: "사용자"}님",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = PtmColors.TextPrimary,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = workplaceName?.let { "$it · 알바" } ?: (TokenStore.email ?: "알바"),
                fontSize = 14.sp,
                color = PtmColors.TextTertiary,
            )
            Spacer(Modifier.height(16.dp))
            HorizontalDivider(color = PtmColors.Divider)
            Spacer(Modifier.height(14.dp))
            Row(modifier = Modifier.fillMaxWidth()) {
                PtmStatColumn("이번 주 근무", "${shiftsCount}건")
                PtmStatColumn("출근 기록", "${checkInCount}회")
                PtmStatColumn("예상 급여", won(estimatedPay))
            }
        }

        PtmCard(contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp)) {
            PtmMenuRow("프로필 수정") {
                context.startActivity(Intent(context, ProfileEditActivity::class.java))
            }
            HorizontalDivider(color = PtmColors.Divider)
            PtmMenuRow("매장 멤버") {
                context.startActivity(Intent(context, MembersActivity::class.java))
            }
            HorizontalDivider(color = PtmColors.Divider)
            PtmMenuRow("알림 설정") {
                scope.launch {
                    val setting = runCatching { Network.api.getNotificationSetting() }.getOrNull()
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
