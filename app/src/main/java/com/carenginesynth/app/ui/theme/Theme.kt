package com.carenginesynth.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val MotorsportBg = Color(0xFF0B0D12)
val MotorsportSurface = Color(0xFF151922)
val MotorsportCard = Color(0xFF1C212E)
val MotorsportBorder = Color(0xFF283044)
val MotorsportRed = Color(0xFFFF2E3B)
val MotorsportAmber = Color(0xFFFFB020)
val MotorsportCyan = Color(0xFF00E5FF)
val MotorsportGreen = Color(0xFF22C55E)
val MotorsportTextPrimary = Color(0xFFF3F6FC)
val MotorsportTextMuted = Color(0xFF8C96AA)

private val MotorsportColorScheme = darkColorScheme(
    primary = MotorsportRed,
    secondary = MotorsportAmber,
    tertiary = MotorsportCyan,
    background = MotorsportBg,
    surface = MotorsportSurface,
    surfaceVariant = MotorsportCard,
    onPrimary = Color.White,
    onSecondary = Color(0xFF0B0D12),
    onBackground = MotorsportTextPrimary,
    onSurface = MotorsportTextPrimary,
    onSurfaceVariant = MotorsportTextMuted,
    outline = MotorsportBorder
)

@Composable
fun CarEngineSynthTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = MotorsportColorScheme,
        content = content
    )
}
