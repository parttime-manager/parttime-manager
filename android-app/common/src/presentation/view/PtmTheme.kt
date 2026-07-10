package com.example.ptmanagercommon.presentation.view

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ptmanagercommon.R

/**
 * Opaque Liquid / Soft Relief design tokens shared by both Employee and Employer apps.
 * Matches docs/features/design.md.
 */
object PtmColors {
    val Brand = Color(0xFF024099)
    val BrandDeep = Color(0xFF102956)
    val BrandBg = Color(0xFFF5F9FF)
    val BrandLight = Color(0xFFEDF4FD)
    val BrandChip = Color(0xFFEAF2FE)
    val BrandBorder = Color(0xFFCFE2F8)
    val OnBrandSecondary = Color(0xFFE8F1FF)

    val TextPrimary = Color(0xFF191F28)
    val TextSecondary = Color(0xFF333D4B)
    val TextTertiary = Color(0xFF596579)

    val SurfaceGray = Color(0xFFF3F6FB)
    val White = Color(0xFFFFFFFF)
    val NavSurfaceBottom = Color(0xFFF9FAFC)
    val Border = Color(0xFFD8DFE7)
    val Divider = Color(0xFFE7ECF2)
    val ReliefShadow = Color(0xFFEBEEF2)
    val ReliefShadowStrong = Color(0xFFE1E6EC)

    val WarnOrange = Color(0xFFB45309)
    val WarnBg = Color(0xFFFFF8EE)
    val WarnBorder = Color(0xFFFFE3B8)

    val AccentGreen = Color(0xFF147A38)
    val AccentGreenBg = Color(0xFFE7F6EC)
    val AccentRed = Color(0xFFD42A2A)
    val AccentRedBg = Color(0xFFFEE2E2)

    val CatNotice = Brand
    val CatNoticeBg = Color(0xFFEAF2FE)
    val CatHandover = Color(0xFF147A38)
    val CatHandoverBg = Color(0xFFE7F6EC)
    val CatSwap = Color(0xFFB45309)
    val CatSwapBg = Color(0xFFFEF3E2)
}

object PtmDimens {
    val ScreenPadding = 20.dp
    val SectionSpacing = 24.dp
    val CardRadius = 28.dp
    val MediumRadius = 20.dp
    val ControlRadius = 18.dp
    val PrimaryButtonHeight = 52.dp
    val MinTouchTarget = 48.dp
    val BottomNavClearance = 112.dp
}

private val PtmLightColorScheme = lightColorScheme(
    primary = PtmColors.Brand,
    onPrimary = PtmColors.White,
    primaryContainer = PtmColors.BrandBg,
    onPrimaryContainer = PtmColors.TextPrimary,
    secondary = PtmColors.Brand,
    onSecondary = PtmColors.White,
    secondaryContainer = PtmColors.BrandChip,
    onSecondaryContainer = PtmColors.Brand,
    background = PtmColors.SurfaceGray,
    onBackground = PtmColors.TextPrimary,
    surface = PtmColors.White,
    onSurface = PtmColors.TextPrimary,
    surfaceVariant = PtmColors.SurfaceGray,
    onSurfaceVariant = PtmColors.TextSecondary,
    outline = PtmColors.Border,
    outlineVariant = PtmColors.Divider,
    error = PtmColors.AccentRed,
    onError = PtmColors.White,
)

private val defaultType = Typography()
private val NanumSquareNeo = FontFamily(
    Font(R.font.nanum_square_neo_regular, FontWeight.Normal),
    Font(R.font.nanum_square_neo_bold, FontWeight.Bold),
)

private val PtmTypography = Typography(
    displayLarge = defaultType.displayLarge.copy(fontFamily = NanumSquareNeo),
    displayMedium = defaultType.displayMedium.copy(fontFamily = NanumSquareNeo),
    displaySmall = defaultType.displaySmall.copy(fontFamily = NanumSquareNeo),
    headlineLarge = defaultType.headlineLarge.copy(fontFamily = NanumSquareNeo),
    headlineMedium = defaultType.headlineMedium.copy(fontFamily = NanumSquareNeo),
    titleSmall = defaultType.titleSmall.copy(fontFamily = NanumSquareNeo),
    bodySmall = defaultType.bodySmall.copy(fontFamily = NanumSquareNeo),
    labelSmall = defaultType.labelSmall.copy(fontFamily = NanumSquareNeo),
    headlineSmall = TextStyle(
        fontFamily = NanumSquareNeo,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.2).sp,
        color = PtmColors.TextPrimary,
    ),
    titleLarge = TextStyle(
        fontFamily = NanumSquareNeo,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.2).sp,
        color = PtmColors.TextPrimary,
    ),
    titleMedium = TextStyle(
        fontFamily = NanumSquareNeo,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        color = PtmColors.TextPrimary,
    ),
    bodyLarge = TextStyle(
        fontFamily = NanumSquareNeo,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = NanumSquareNeo,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        color = PtmColors.TextSecondary,
    ),
    labelLarge = TextStyle(
        fontFamily = NanumSquareNeo,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 20.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = NanumSquareNeo,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        color = PtmColors.TextTertiary,
    ),
)

private val PtmShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(PtmDimens.ControlRadius),
    large = RoundedCornerShape(PtmDimens.MediumRadius),
    extraLarge = RoundedCornerShape(PtmDimens.CardRadius),
)

@Composable
fun PtmTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = PtmLightColorScheme,
        typography = PtmTypography,
        shapes = PtmShapes,
        content = content,
    )
}
