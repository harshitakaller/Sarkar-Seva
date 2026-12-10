package com.sarkarseva.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object SevaColors {
    val CreamBg = Color(0xFFFAF9F5)
    val SurfaceWhite = Color(0xFFFFFFFF)
    val SurfaceMuted = Color(0xFFF5F4F0)
    val Ink = Color(0xFF1A1A2E)
    val MutedInk = Color(0xFF47464C)
    val Primary = Color(0xFFA04100)
    val PrimaryDark = Color(0xFF823400)
    val Accent = Color(0xFFFF6B00)
    val Line = Color(0xFFE4DFDA)

    val Emerald = Color(0xFF047857)
    val EmeraldSoft = Color(0xFFECFDF5)
    val Amber = Color(0xFFB45309)
    val AmberSoft = Color(0xFFFFFBEB)
    val Crimson = Color(0xFFB91C1C)
    val CrimsonSoft = Color(0xFFFEF2F2)
    val Slate = Color(0xFF334155)
    val SlateSoft = Color(0xFFF1F5F9)
}

private val LightColors = lightColorScheme(
    primary = SevaColors.Primary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFEDE0),
    onPrimaryContainer = SevaColors.PrimaryDark,
    secondary = SevaColors.Emerald,
    onSecondary = Color.White,
    secondaryContainer = SevaColors.EmeraldSoft,
    onSecondaryContainer = SevaColors.Emerald,
    tertiary = SevaColors.Ink,
    onTertiary = Color.White,
    background = SevaColors.CreamBg,
    onBackground = SevaColors.Ink,
    surface = SevaColors.SurfaceWhite,
    onSurface = SevaColors.Ink,
    surfaceVariant = SevaColors.SurfaceMuted,
    onSurfaceVariant = SevaColors.MutedInk,
    outline = SevaColors.Line,
    error = SevaColors.Crimson,
    errorContainer = SevaColors.CrimsonSoft,
    onErrorContainer = SevaColors.Crimson,
)

private val SevaTypography = Typography(
    headlineLarge = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 28.sp,
        lineHeight = 34.sp,
        color = SevaColors.Ink,
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        color = SevaColors.Ink,
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 18.sp,
        lineHeight = 24.sp,
        color = SevaColors.Ink,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        color = SevaColors.Ink,
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp,
        color = SevaColors.Ink,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        color = SevaColors.MutedInk,
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        lineHeight = 16.sp,
    ),
)

@Composable
fun SarkarSevaTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LightColors,
        typography = SevaTypography,
        content = content,
    )
}
