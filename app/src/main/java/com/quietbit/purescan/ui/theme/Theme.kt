package com.quietbit.purescan.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.quietbit.purescan.domain.model.ThemeMode

private val EmeraldPrimaryLight = Color(0xFF0D6E5B)
private val EmeraldOnPrimaryLight = Color(0xFFFFFFFF)
private val EmeraldContainerLight = Color(0xFFA7F3D0)
private val EmeraldOnContainerLight = Color(0xFF022C22)

private val EmeraldPrimaryDark = Color(0xFF34D399)
private val EmeraldOnPrimaryDark = Color(0xFF022C22)
private val EmeraldContainerDark = Color(0xFF064E3B)
private val EmeraldOnContainerDark = Color(0xFFD1FAE5)

private val LightColorScheme = lightColorScheme(
    primary = EmeraldPrimaryLight,
    onPrimary = EmeraldOnPrimaryLight,
    primaryContainer = EmeraldContainerLight,
    onPrimaryContainer = EmeraldOnContainerLight,
    secondary = Color(0xFF2E5E54),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD4EAE4),
    onSecondaryContainer = Color(0xFF0D2822),
    tertiary = Color(0xFF1E4D7B),
    onTertiary = Color(0xFFFFFFFF),
    background = Color(0xFFF7FAF9),
    onBackground = Color(0xFF111816),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF111816),
    surfaceVariant = Color(0xFFE4ECE9),
    onSurfaceVariant = Color(0xFF3F4946),
    outline = Color(0xFF6F7A76)
)

private val DarkColorScheme = darkColorScheme(
    primary = EmeraldPrimaryDark,
    onPrimary = EmeraldOnPrimaryDark,
    primaryContainer = EmeraldContainerDark,
    onPrimaryContainer = EmeraldOnContainerDark,
    secondary = Color(0xFF99CFC2),
    onSecondary = Color(0xFF07372D),
    secondaryContainer = Color(0xFF1C4E43),
    onSecondaryContainer = Color(0xFFB5EBDD),
    tertiary = Color(0xFF93C5FD),
    onTertiary = Color(0xFF0B2948),
    background = Color(0xFF0E1412),
    onBackground = Color(0xFFE2EAE7),
    surface = Color(0xFF141C19),
    onSurface = Color(0xFFE2EAE7),
    surfaceVariant = Color(0xFF25302C),
    onSurfaceVariant = Color(0xFFBFC9C5),
    outline = Color(0xFF89938F)
)

private val PureOledBlackColorScheme = darkColorScheme(
    primary = Color(0xFF34D399),
    onPrimary = Color(0xFF000000),
    primaryContainer = Color(0xFF053B2C),
    onPrimaryContainer = Color(0xFFD1FAE5),
    secondary = Color(0xFF6EE7B7),
    onSecondary = Color(0xFF000000),
    secondaryContainer = Color(0xFF0A221B),
    onSecondaryContainer = Color(0xFFD1FAE5),
    tertiary = Color(0xFF93C5FD),
    onTertiary = Color(0xFF000000),
    background = Color(0xFF000000),
    onBackground = Color(0xFFF3F4F6),
    surface = Color(0xFF000000),
    onSurface = Color(0xFFF3F4F6),
    surfaceContainer = Color(0xFF0A0D0C),
    surfaceContainerHigh = Color(0xFF111614),
    surfaceVariant = Color(0xFF121816),
    onSurfaceVariant = Color(0xFFC7D0CC),
    outline = Color(0xFF333D39)
)

val PureScanTypography = Typography(
    headlineSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 28.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp
    )
)

@Composable
fun PureScanTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val colorScheme = when (themeMode) {
        ThemeMode.SYSTEM -> if (systemDark) DarkColorScheme else LightColorScheme
        ThemeMode.LIGHT -> LightColorScheme
        ThemeMode.DARK -> DarkColorScheme
        ThemeMode.OLED_BLACK -> PureOledBlackColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = PureScanTypography,
        content = content
    )
}
