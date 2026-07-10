package com.example.ptmanagercommon.presentation.view

import com.example.ptmanagercommon.domain.repository.AppDeps
import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.os.Build
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.ptmanagercommon.domain.model.HandoverDto
import com.example.ptmanagercommon.domain.model.NoticeDto
import com.example.ptmanagercommon.domain.model.NotificationSettingDto
import com.example.ptmanagercommon.domain.model.NotificationSettingUpdate
import com.example.ptmanagercommon.domain.model.PayrollItem
import com.example.ptmanagercommon.domain.model.UserDto
import com.example.ptmanagercommon.domain.model.WeeklyCost
import java.time.YearMonth

fun ComponentActivity.setPtmContent(content: @Composable () -> Unit) {
    enableEdgeToEdge(
        statusBarStyle = SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT),
        navigationBarStyle = SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT),
    )
    setContent {
        PtmTheme(content = content)
    }
}

fun Context.toast(msg: String, long: Boolean = false) =
    Toast.makeText(this, msg, if (long) Toast.LENGTH_LONG else Toast.LENGTH_SHORT).show()

internal fun ComponentActivity.registerNotifications() {
    val permission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
    ) {
        permission.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
    AppDeps.push.registerCurrentToken()
}

internal suspend fun performLogout(context: Context) {
    runCatching { AppDeps.push.currentToken()?.let { AppDeps.notifications.deleteDeviceToken(it) } }
    runCatching { AppDeps.auth.logout() }
    AppDeps.push.invalidateLocalToken()
    AppDeps.session.clear()
    context.startActivity(
        Intent(context, LoginActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        },
    )
}

@Composable
fun rememberResumeCounter(): Int {
    val lifecycleOwner = LocalLifecycleOwner.current
    var counter by remember { mutableIntStateOf(0) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                counter++
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    return counter
}

@Composable
fun PtmScreenScaffold(
    title: String,
    onBack: (() -> Unit)? = null,
    trailingAction: (@Composable RowScope.() -> Unit)? = null,
    bottomBar: (@Composable () -> Unit)? = null,
    content: @Composable (PaddingValues) -> Unit,
) {
    Scaffold(
        containerColor = PtmColors.SurfaceGray,
        topBar = {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(PtmColors.SurfaceGray)
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (onBack != null) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(PtmDimens.MinTouchTarget)
                            .testTag("btn_back"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "뒤로가기",
                            tint = PtmColors.TextPrimary,
                        )
                    }
                } else {
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    text = title,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = PtmColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (trailingAction != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        content = trailingAction,
                    )
                }
            }
        },
        bottomBar = { bottomBar?.invoke() },
        content = content,
    )
}

@Composable
fun PtmFloatingActionBar(
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Surface(
            shape = CircleShape,
            color = PtmColors.White,
            shadowElevation = 8.dp,
            border = BorderStroke(1.dp, PtmColors.ReliefShadow),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                content = content,
            )
        }
    }
}

data class PtmNavTab(
    val route: String,
    val label: String,
    val icon: ImageVector,
    val badge: Boolean = false,
)

@Composable
fun PtmFloatingBottomNav(
    tabs: List<PtmNavTab>,
    currentRoute: String?,
    onSelect: (PtmNavTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 72.dp)
                .shadow(elevation = 4.dp, shape = CircleShape, ambientColor = PtmColors.ReliefShadowStrong)
                .clip(CircleShape)
                .background(
                    Brush.verticalGradient(
                        listOf(PtmColors.White, PtmColors.NavSurfaceBottom),
                    ),
                )
                .border(1.dp, PtmColors.ReliefShadow, CircleShape)
                .padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            tabs.forEach { tab ->
                val selected = currentRoute == tab.route
                val tint = if (selected) PtmColors.Brand else PtmColors.TextTertiary
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(CircleShape)
                        .selectable(selected, role = Role.Tab) { onSelect(tab) }
                        .padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = 48.dp, height = 30.dp)
                            .background(if (selected) PtmColors.BrandChip else Color.Transparent, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = tab.icon,
                            contentDescription = null,
                            tint = tint,
                            modifier = Modifier.size(22.dp),
                        )
                        if (tab.badge) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .align(Alignment.TopEnd)
                                    .clip(CircleShape)
                                    .background(PtmColors.AccentRed),
                            )
                        }
                    }
                    Text(
                        text = tab.label,
                        fontSize = 11.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = tint,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
fun PtmCard(
    modifier: Modifier = Modifier,
    containerColor: Color = PtmColors.White,
    borderColor: Color = PtmColors.ReliefShadow,
    onClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(20.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(PtmDimens.CardRadius)
    Surface(
        shape = shape,
        color = containerColor,
        shadowElevation = 1.dp,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clip(shape).clickable(onClick = onClick) else Modifier),
    ) {
        Column(modifier = Modifier.padding(contentPadding), content = content)
    }
}

@Composable
fun PtmHeroCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    PtmCard(
        modifier = modifier,
        containerColor = PtmColors.Brand,
        borderColor = PtmColors.BrandDeep,
        onClick = onClick,
        contentPadding = PaddingValues(0.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Brush.linearGradient(listOf(PtmColors.BrandDeep, PtmColors.Brand)))
                .padding(22.dp),
            content = content,
        )
    }
}

@Composable
fun PtmPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
) {
    Button(
        onClick = onClick,
        enabled = enabled && !loading,
        shape = RoundedCornerShape(PtmDimens.ControlRadius),
        colors = ButtonDefaults.buttonColors(
            containerColor = PtmColors.Brand,
            contentColor = PtmColors.White,
            disabledContainerColor = PtmColors.Border,
            disabledContentColor = PtmColors.TextTertiary,
        ),
        elevation = ButtonDefaults.buttonElevation(defaultElevation = 2.dp),
        modifier = modifier
            .heightIn(min = PtmDimens.PrimaryButtonHeight),
    ) {
        if (loading) {
            CircularProgressIndicator(
                strokeWidth = 2.dp,
                color = PtmColors.White,
                modifier = Modifier.size(20.dp),
            )
        } else {
            Text(
                text = text,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun PtmOutlineButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentColor: Color = PtmColors.TextPrimary,
    borderColor: Color = PtmColors.Border,
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(PtmDimens.ControlRadius),
        border = BorderStroke(1.dp, borderColor),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = PtmColors.White,
            contentColor = contentColor,
        ),
        modifier = modifier.heightIn(min = PtmDimens.MinTouchTarget),
    ) {
        Text(
            text = text,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun PtmDangerButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    PtmOutlineButton(
        text = text,
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        contentColor = PtmColors.AccentRed,
        borderColor = PtmColors.AccentRed.copy(alpha = 0.45f),
    )
}

@Composable
fun PtmTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    singleLine: Boolean = true,
    minLines: Int = 1,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = label,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = PtmColors.TextSecondary,
            modifier = Modifier.padding(start = 4.dp, bottom = 6.dp),
        )
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            placeholder = if (placeholder.isNotEmpty()) {
                { Text(placeholder, color = PtmColors.TextTertiary, fontSize = 14.sp) }
            } else null,
            singleLine = singleLine,
            minLines = minLines,
            visualTransformation = visualTransformation,
            keyboardOptions = keyboardOptions,
            shape = RoundedCornerShape(PtmDimens.ControlRadius),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = PtmColors.White,
                unfocusedContainerColor = PtmColors.White,
                focusedBorderColor = PtmColors.Brand,
                unfocusedBorderColor = PtmColors.Border,
                focusedTextColor = PtmColors.TextPrimary,
                unfocusedTextColor = PtmColors.TextPrimary,
            ),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
fun PtmFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = CircleShape
    Surface(
        shape = shape,
        color = if (selected) PtmColors.BrandChip else PtmColors.White,
        border = BorderStroke(1.dp, if (selected) PtmColors.BrandBorder else PtmColors.Border),
        modifier = modifier
            .heightIn(min = PtmDimens.MinTouchTarget)
            .clip(shape)
            .clickable(role = Role.Button, onClick = onClick),
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                fontSize = 13.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) PtmColors.Brand else PtmColors.TextSecondary,
                maxLines = 1,
            )
        }
    }
}

@Composable
fun PtmBadge(
    text: String,
    backgroundColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(backgroundColor)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = contentColor,
            maxLines = 1,
        )
    }
}

@Composable
fun PtmSwapStatusBadge(status: String?, overrideLabel: String? = null) {
    val label = overrideLabel ?: swapStatusLabel(status)
    val (bg, fg) = when (status) {
        "APPROVED" -> PtmColors.AccentGreenBg to PtmColors.AccentGreen
        "REJECTED" -> PtmColors.AccentRedBg to PtmColors.AccentRed
        else -> PtmColors.WarnBg to PtmColors.WarnOrange
    }
    PtmBadge(text = label, backgroundColor = bg, contentColor = fg)
}

@Composable
fun PtmSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(if (onActionClick != null) Modifier.clickable(onClick = onActionClick) else Modifier)
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold,
            color = PtmColors.TextPrimary,
        )
        if (actionLabel != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = actionLabel,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = PtmColors.TextTertiary,
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = PtmColors.TextTertiary,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
fun PtmEmptyState(
    message: String,
    modifier: Modifier = Modifier,
) {
    PtmCard(modifier = modifier, contentPadding = PaddingValues(vertical = 28.dp, horizontal = 20.dp)) {
        Text(
            text = message,
            fontSize = 14.sp,
            color = PtmColors.TextTertiary,
            modifier = Modifier.align(Alignment.CenterHorizontally),
        )
    }
}

@Composable
fun PtmInfoRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = label,
            fontSize = 14.sp,
            color = PtmColors.TextTertiary,
            modifier = Modifier.padding(end = 16.dp),
        )
        Text(
            text = value,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = PtmColors.TextPrimary,
        )
    }
}

@Composable
fun PtmMenuRow(
    title: String,
    subtitle: String? = null,
    tint: Color = PtmColors.TextPrimary,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = tint,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    fontSize = 12.sp,
                    color = PtmColors.TextTertiary,
                )
            }
        }
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = PtmColors.TextTertiary,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
fun RowScope.PtmStatColumn(label: String, value: String) {
    Column(
        modifier = Modifier.weight(1f),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(text = label, fontSize = 12.sp, color = PtmColors.TextTertiary)
        Spacer(Modifier.height(4.dp))
        Text(
            text = value,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            color = PtmColors.TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun PtmWeeklyBarChart(
    weeks: List<WeeklyCost>,
    activeWeek: Int,
    modifier: Modifier = Modifier,
) {
    val amounts = LongArray(4)
    weeks.forEach { if (it.week in 1..4) amounts[it.week - 1] = it.amount }
    val maxAmount = amounts.max().coerceAtLeast(1L)

    PtmCard(modifier = modifier) {
        Text(
            text = "주차별 추이",
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = PtmColors.TextPrimary,
        )
        Spacer(Modifier.height(16.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 108.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.Bottom,
        ) {
            for (i in 0..3) {
                val active = i == activeWeek
                val ratio = amounts[i].toFloat() / maxAmount
                val barHeight = (8f + 64f * ratio).dp
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Bottom,
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        text = if (amounts[i] > 0) won(amounts[i]) else "₩0",
                        fontSize = 11.sp,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                        color = if (active) PtmColors.Brand else PtmColors.TextTertiary,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(4.dp))
                    Box(
                        modifier = Modifier
                            .width(28.dp)
                            .height(barHeight)
                            .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp))
                            .background(if (active) PtmColors.Brand else PtmColors.BrandBorder),
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "${i + 1}주차",
                        fontSize = 12.sp,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        color = if (active) PtmColors.Brand else PtmColors.TextTertiary,
                    )
                }
            }
        }
    }
}

@Composable
fun PtmHomeNewsRow(
    categoryLabel: String,
    icon: ImageVector,
    iconBg: Color,
    iconTint: Color,
    timeText: String,
    title: String,
    body: String,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(iconBg),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = categoryLabel,
                tint = iconTint,
                modifier = Modifier.size(20.dp),
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = categoryLabel,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = iconTint,
                )
                if (timeText.isNotBlank()) {
                    Text(
                        text = timeText,
                        fontSize = 11.sp,
                        color = PtmColors.TextTertiary,
                    )
                }
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = title,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = PtmColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (body.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = body,
                    fontSize = 13.sp,
                    color = PtmColors.TextTertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
fun PtmHomeNewsCard(
    noticeTitle: String,
    noticeBody: String,
    noticeTime: String,
    onNoticeClick: () -> Unit,
    handoverTitle: String,
    handoverBody: String,
    handoverTime: String,
    onHandoverClick: () -> Unit,
    swapTitle: String,
    swapBody: String,
    swapTime: String,
    onSwapClick: () -> Unit,
) {
    PtmCard(contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp)) {
        PtmHomeNewsRow(
            categoryLabel = "공지",
            icon = Icons.Rounded.Campaign,
            iconBg = PtmColors.CatNoticeBg,
            iconTint = PtmColors.CatNotice,
            timeText = noticeTime,
            title = noticeTitle,
            body = noticeBody,
            onClick = onNoticeClick,
        )
        HorizontalDivider(color = PtmColors.Divider)
        PtmHomeNewsRow(
            categoryLabel = "인수인계",
            icon = Icons.Rounded.Description,
            iconBg = PtmColors.CatHandoverBg,
            iconTint = PtmColors.CatHandover,
            timeText = handoverTime,
            title = handoverTitle,
            body = handoverBody,
            onClick = onHandoverClick,
        )
        HorizontalDivider(color = PtmColors.Divider)
        PtmHomeNewsRow(
            categoryLabel = "대타요청",
            icon = Icons.Rounded.SwapHoriz,
            iconBg = PtmColors.CatSwapBg,
            iconTint = PtmColors.CatSwap,
            timeText = swapTime,
            title = swapTitle,
            body = swapBody,
            onClick = onSwapClick,
        )
    }
}

@Composable
fun PtmNoticeCard(
    notice: NoticeDto,
    preview: Boolean = false,
    onClick: () -> Unit,
    onDelete: (() -> Unit)? = null,
) {
    PtmCard(onClick = onClick, contentPadding = PaddingValues(18.dp)) {
        Row(verticalAlignment = Alignment.Top) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = notice.title ?: "(제목 없음)",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = PtmColors.TextPrimary,
                )
                val bodyText = if (preview) {
                    notice.body.orEmpty().replace("\n", " ").replace("\r", " ").trim()
                } else {
                    notice.body.orEmpty()
                }
                if (bodyText.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = bodyText,
                        fontSize = 13.sp,
                        color = PtmColors.TextSecondary,
                        maxLines = if (preview) 1 else 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = noticeMeta(notice),
                    fontSize = 12.sp,
                    color = PtmColors.TextTertiary,
                )
            }
            if (onDelete != null) {
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "공지 삭제",
                        tint = PtmColors.AccentRed,
                    )
                }
            }
        }
    }
}

@Composable
fun PtmHandoverCard(
    note: HandoverDto,
    preview: Boolean = false,
    onClick: () -> Unit,
    onDelete: (() -> Unit)? = null,
) {
    PtmCard(onClick = onClick, contentPadding = PaddingValues(18.dp)) {
        Row(verticalAlignment = Alignment.Top) {
            Column(modifier = Modifier.weight(1f)) {
                PtmBadge(
                    text = handoverCategoryLabel(note.category),
                    backgroundColor = PtmColors.CatHandoverBg,
                    contentColor = PtmColors.CatHandover,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = note.title ?: "(제목 없음)",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = PtmColors.TextPrimary,
                )
                val bodyText = if (preview) {
                    note.content.orEmpty().replace("\n", " ").replace("\r", " ").trim()
                } else {
                    note.content.orEmpty()
                }
                if (bodyText.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = bodyText,
                        fontSize = 13.sp,
                        color = PtmColors.TextSecondary,
                        maxLines = if (preview) 1 else 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = handoverMeta(note),
                    fontSize = 12.sp,
                    color = PtmColors.TextTertiary,
                )
            }
            if (onDelete != null) {
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "인수인계 삭제",
                        tint = PtmColors.AccentRed,
                    )
                }
            }
        }
    }
}

@Composable
fun PtmSwapCard(
    title: String,
    subtitle: String,
    badge: @Composable () -> Unit,
    onClick: (() -> Unit)? = null,
) {
    PtmCard(onClick = onClick, contentPadding = PaddingValues(18.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                Text(
                    text = title,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = PtmColors.TextPrimary,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = subtitle,
                    fontSize = 13.sp,
                    color = PtmColors.TextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            badge()
        }
    }
}

@Composable
fun PtmPayrollRowCard(
    item: PayrollItem,
    onClick: (() -> Unit)? = null,
) {
    PtmCard(onClick = onClick, contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.employeeName ?: "직원 #${item.employeeId}",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = PtmColors.TextPrimary,
                )
                Text(
                    text = "${(item.workedMinutes ?: 0) / 60}h",
                    fontSize = 12.sp,
                    color = PtmColors.TextTertiary,
                )
            }
            Text(
                text = won(item.amount ?: 0),
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = PtmColors.TextPrimary,
            )
            if (onClick != null) {
                Spacer(Modifier.width(4.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = PtmColors.TextTertiary,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
fun PtmMemberCard(
    member: UserDto,
    subtitle: String = roleLabel(member),
    isMe: Boolean,
    onRemove: (() -> Unit)? = null,
) {
    PtmCard(contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = member.name ?: "이름 없음",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = PtmColors.TextPrimary,
                    )
                    if (isMe) {
                        Spacer(Modifier.width(8.dp))
                        PtmBadge(
                            text = "나",
                            backgroundColor = PtmColors.BrandChip,
                            contentColor = PtmColors.Brand,
                        )
                    }
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    fontSize = 13.sp,
                    color = PtmColors.TextTertiary,
                )
            }
            if (onRemove != null) {
                TextButton(onClick = onRemove) {
                    Text(
                        text = "내보내기",
                        color = PtmColors.AccentRed,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

@Composable
fun PtmConfirmDialog(
    title: String,
    message: String,
    confirmText: String,
    isDestructive: Boolean = false,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PtmColors.White,
        title = { Text(title, fontWeight = FontWeight.Bold, color = PtmColors.TextPrimary) },
        text = { Text(message, color = PtmColors.TextSecondary) },
        confirmButton = {
            TextButton(onClick = { onDismiss(); onConfirm() }) {
                Text(
                    text = confirmText,
                    color = if (isDestructive) PtmColors.AccentRed else PtmColors.Brand,
                    fontWeight = FontWeight.Bold,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("취소", color = PtmColors.TextTertiary)
            }
        },
    )
}

@Composable
fun PtmMonthPickerDialog(
    onPicked: (YearMonth) -> Unit,
    onDismiss: () -> Unit,
) {
    var year by remember { mutableIntStateOf(YearMonth.now().year) }
    val months = remember(year) { (1..12).map { YearMonth.of(year, it) } }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PtmColors.White,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(enabled = year > 1900, onClick = { year-- }) { Text("이전 해") }
                Text("${year}년", fontWeight = FontWeight.Bold)
                TextButton(enabled = year < 2100, onClick = { year++ }) { Text("다음 해") }
            }
        },
        text = {
            LazyColumn(modifier = Modifier.heightIn(max = 320.dp)) {
                items(months) { ym ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onPicked(ym)
                                onDismiss()
                            }
                            .padding(vertical = 12.dp, horizontal = 8.dp),
                    ) {
                        Text(
                            text = "${ym.year}년 ${ym.monthValue}월",
                            fontSize = 15.sp,
                            color = PtmColors.TextPrimary,
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("닫기", color = PtmColors.TextTertiary) }
        },
    )
}

@Composable
fun PtmNotificationSettingDialog(
    setting: NotificationSettingDto,
    onSave: (NotificationSettingUpdate) -> Unit,
    onDismiss: () -> Unit,
) {
    val labels = listOf("대타 알림", "공지 알림", "출퇴근 알림", "가입 신청 알림")
    val states = remember(setting) {
        mutableStateListOf(
            setting.swapEnabled,
            setting.noticeEnabled,
            setting.attendanceEnabled,
            setting.joinRequestEnabled,
        )
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PtmColors.White,
        title = { Text("알림 설정", fontWeight = FontWeight.Bold, color = PtmColors.TextPrimary) },
        text = {
            Column {
                labels.forEachIndexed { index, label ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { states[index] = !states[index] }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(
                            checked = states[index],
                            onCheckedChange = { states[index] = it },
                            colors = CheckboxDefaults.colors(checkedColor = PtmColors.Brand),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(text = label, fontSize = 15.sp, color = PtmColors.TextPrimary)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onSave(
                        NotificationSettingUpdate(
                            swapEnabled = states[0],
                            noticeEnabled = states[1],
                            attendanceEnabled = states[2],
                            joinRequestEnabled = states[3],
                        ),
                    )
                    onDismiss()
                },
            ) {
                Text("저장", color = PtmColors.Brand, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("취소", color = PtmColors.TextTertiary) }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PtmTimeRangePickerDialog(
    initialStartHour: Int = 18,
    initialStartMinute: Int = 0,
    initialEndHour: Int = 22,
    initialEndMinute: Int = 0,
    onPicked: (startTime: String, endTime: String) -> Unit,
    onDismiss: () -> Unit,
) {
    var pickingEnd by remember { mutableStateOf(false) }
    val startState = rememberTimePickerState(
        initialHour = initialStartHour,
        initialMinute = initialStartMinute,
        is24Hour = true,
    )
    val endState = rememberTimePickerState(
        initialHour = initialEndHour,
        initialMinute = initialEndMinute,
        is24Hour = true,
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PtmColors.White,
        title = {
            Text(
                text = if (!pickingEnd) "시작 시간" else "종료 시간",
                fontWeight = FontWeight.Bold,
                color = PtmColors.TextPrimary,
            )
        },
        text = {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                if (!pickingEnd) {
                    TimePicker(state = startState)
                } else {
                    TimePicker(state = endState)
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (!pickingEnd) {
                        pickingEnd = true
                    } else {
                        val start = "%02d:%02d:00".format(startState.hour, startState.minute)
                        val end = "%02d:%02d:00".format(endState.hour, endState.minute)
                        onPicked(start, end)
                        onDismiss()
                    }
                },
            ) {
                Text(
                    text = if (!pickingEnd) "다음" else "확인",
                    color = PtmColors.Brand,
                    fontWeight = FontWeight.Bold,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("취소", color = PtmColors.TextTertiary) }
        },
    )
}
