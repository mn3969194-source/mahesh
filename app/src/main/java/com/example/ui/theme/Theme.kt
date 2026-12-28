package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val MaheshColorScheme = darkColorScheme(
    primary = PrimaryViolet,
    onPrimary = Color.White,
    primaryContainer = PrimaryBlue,
    onPrimaryContainer = Color.White,
    secondary = AccentGreen,
    onSecondary = AccentGreenDark,
    secondaryContainer = PanelButton,
    onSecondaryContainer = Color(0xFFF5F5FF),
    tertiary = DiamondCyan,
    onTertiary = Color(0xFF061E26),
    background = Color(0xFF0B1228),
    onBackground = Color.White,
    surface = PanelDark,
    onSurface = Color.White,
    surfaceVariant = PanelDarkDeep,
    onSurfaceVariant = TextMuted,
    outline = PanelLine,
    outlineVariant = Color(0xFF464B65),
)

@Composable
fun MyApplicationTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = MaheshColorScheme,
        typography = Typography,
        content = content
    )
}
