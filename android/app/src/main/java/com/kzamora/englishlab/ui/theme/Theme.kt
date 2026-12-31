package com.kzamora.englishlab.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object LabColors {
    val Canvas = Color(0xFFF4F5F7)
    val CardWhite = Color(0xFFFFFFFF)
    val InkPrimary = Color(0xFF111827)
    val InkSecondary = Color(0xFF6B7280)
    val BorderSubtle = Color(0xFFE6E8EE)
    val PillSurface = Color(0xFFF1F2F6)
    val Purple = Color(0xFF8347FF)
    val PurpleSoft = Color(0xFFF1EAFF)
    val LimeBg = Color(0xFFE5F9C0)
    val LimeBorder = Color(0xFF89D338)
    val LimeButton = Color(0xFF9BE258)
    val LimeStep = Color(0xFFD3F396)
    val Teal = Color(0xFF0B5F75)
    val TealSoft = Color(0xFFE1F1F5)
    val CoralBg = Color(0xFFFFE4E6)
    val CoralBorder = Color(0xFFF43F5E)
    val CoralText = Color(0xFFBE123C)
}

private val LightColors = lightColorScheme(
    primary = LabColors.Purple,
    secondary = LabColors.Teal,
    background = LabColors.Canvas,
    surface = LabColors.CardWhite,
    surfaceVariant = LabColors.PillSurface,
    outline = LabColors.BorderSubtle,
    onPrimary = Color.White,
    onSecondary = Color.White,
    onBackground = LabColors.InkPrimary,
    onSurface = LabColors.InkPrimary,
    onSurfaceVariant = LabColors.InkSecondary
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFA78BFA),
    secondary = Color(0xFF38BDF8),
    background = Color(0xFF111318),
    surface = Color(0xFF1B1F27),
    surfaceVariant = Color(0xFF252A34),
    outline = Color(0xFF323846),
    onPrimary = Color(0xFF1E103C),
    onSecondary = Color(0xFF062C2B),
    onBackground = Color(0xFFF3F4F6),
    onSurface = Color(0xFFF3F4F6),
    onSurfaceVariant = Color(0xFF9CA3AF)
)

@Composable
fun EnglishLabTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content
    )
}
