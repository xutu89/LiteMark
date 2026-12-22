package com.litemark.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object LiteMarkColors {
    val Celadon = Color(0xFF0F766E)
    val CeladonDark = Color(0xFF115E59)
    val MintSoft = Color(0xFFCCFBF1)
    val MintLight = Color(0xFF5EEAD4)

    val PaperBg = Color(0xFFF8FAFC)
    val SurfaceCard = Color(0xFFFFFFFF)
    val SurfaceSubtle = Color(0xFFF1F5F9)
    val Ink = Color(0xFF0F172A)
    val InkMuted = Color(0xFF475569)
    val BorderLight = Color(0xFFE2E8F0)

    val DarkBg = Color(0xFF0B1220)
    val DarkSurface = Color(0xFF131C2E)
    val DarkSurfaceVariant = Color(0xFF1E293B)

    val PrivacyGreen = Color(0xFF059669)
    val PrivacyGreenSoft = Color(0xFFD1FAE5)
    val WarningAmber = Color(0xFFD97706)
    val WarningAmberSoft = Color(0xFFFEF3C7)
    val DangerRed = Color(0xFFDC2626)
}

private val LightColorScheme = lightColorScheme(
    primary = LiteMarkColors.Celadon,
    onPrimary = Color.White,
    primaryContainer = LiteMarkColors.MintSoft,
    onPrimaryContainer = Color(0xFF042F2E),
    secondary = Color(0xFF334155),
    onSecondary = Color.White,
    secondaryContainer = LiteMarkColors.SurfaceSubtle,
    onSecondaryContainer = LiteMarkColors.Ink,
    tertiary = LiteMarkColors.PrivacyGreen,
    onTertiary = Color.White,
    background = LiteMarkColors.PaperBg,
    onBackground = LiteMarkColors.Ink,
    surface = LiteMarkColors.SurfaceCard,
    onSurface = LiteMarkColors.Ink,
    surfaceVariant = LiteMarkColors.SurfaceSubtle,
    onSurfaceVariant = LiteMarkColors.InkMuted,
    outline = Color(0xFFCBD5E1),
    outlineVariant = LiteMarkColors.BorderLight
)

private val DarkColorScheme = darkColorScheme(
    primary = LiteMarkColors.MintLight,
    onPrimary = Color(0xFF042F2E),
    primaryContainer = LiteMarkColors.CeladonDark,
    onPrimaryContainer = LiteMarkColors.MintSoft,
    secondary = Color(0xFFCBD5E1),
    onSecondary = Color(0xFF0F172A),
    secondaryContainer = LiteMarkColors.DarkSurfaceVariant,
    onSecondaryContainer = Color(0xFFF1F5F9),
    tertiary = Color(0xFF34D399),
    onTertiary = Color(0xFF022C22),
    background = LiteMarkColors.DarkBg,
    onBackground = Color(0xFFF1F5F9),
    surface = LiteMarkColors.DarkSurface,
    onSurface = Color(0xFFF1F5F9),
    surfaceVariant = LiteMarkColors.DarkSurfaceVariant,
    onSurfaceVariant = Color(0xFF94A3B8),
    outline = Color(0xFF334155),
    outlineVariant = Color(0xFF1E293B)
)

private val LiteMarkTypography = Typography(
    headlineSmall = TextStyle(
        fontSize = 24.sp,
        lineHeight = 32.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.3).sp
    ),
    titleLarge = TextStyle(
        fontSize = 20.sp,
        lineHeight = 28.sp,
        fontWeight = FontWeight.SemiBold
    ),
    titleMedium = TextStyle(
        fontSize = 16.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.SemiBold
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Normal
    ),
    labelLarge = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Medium
    ),
    labelSmall = TextStyle(
        fontSize = 11.sp,
        lineHeight = 14.sp,
        fontWeight = FontWeight.Medium
    )
)

@Composable
fun LiteMarkTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = LiteMarkTypography,
        content = content
    )
}
