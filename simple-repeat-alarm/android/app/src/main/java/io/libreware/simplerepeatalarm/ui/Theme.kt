package io.libreware.simplerepeatalarm.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private val Light = lightColorScheme(
    primary = Color(0xFFD9502A),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFE4DA),
    onPrimaryContainer = Color(0xFF3A1206),
    secondaryContainer = Color(0xFFEDEBE7),
    onSecondaryContainer = Color(0xFF1B1B1A),
    tertiaryContainer = Color(0xFFFFE4DA),
    onTertiaryContainer = Color(0xFF3A1206),
    background = Color(0xFFFAFAF8),
    onBackground = Color(0xFF1B1B1A),
    surface = Color(0xFFFAFAF8),
    onSurface = Color(0xFF1B1B1A),
    surfaceVariant = Color(0xFFEDEBE7),
    onSurfaceVariant = Color(0xFF6B6A66),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF5F4F1),
    surfaceContainer = Color(0xFFF1F0EC),
    surfaceContainerHigh = Color(0xFFEEEDE9),
    surfaceContainerHighest = Color(0xFFE8E7E3),
    outline = Color(0xFFCFCDC8),
    outlineVariant = Color(0xFFE3E1DC),
    error = Color(0xFFC62828),
)

private val Dark = darkColorScheme(
    primary = Color(0xFFFF7D57),
    onPrimary = Color(0xFF2B0B02),
    primaryContainer = Color(0xFF4A2014),
    onPrimaryContainer = Color(0xFFFFDBCF),
    secondaryContainer = Color(0xFF2A2A2C),
    onSecondaryContainer = Color(0xFFEDEDED),
    tertiaryContainer = Color(0xFF4A2014),
    onTertiaryContainer = Color(0xFFFFDBCF),
    background = Color(0xFF0F0F10),
    onBackground = Color(0xFFEDEDED),
    surface = Color(0xFF0F0F10),
    onSurface = Color(0xFFEDEDED),
    surfaceVariant = Color(0xFF242426),
    onSurfaceVariant = Color(0xFF9C9CA0),
    surfaceContainerLowest = Color(0xFF0A0A0B),
    surfaceContainerLow = Color(0xFF161618),
    surfaceContainer = Color(0xFF1A1A1C),
    surfaceContainerHigh = Color(0xFF1F1F21),
    surfaceContainerHighest = Color(0xFF262628),
    outline = Color(0xFF45454A),
    outlineVariant = Color(0xFF2E2E31),
    error = Color(0xFFFF8A80),
)

private val Base = Typography()
private val AppTypography = Base.copy(
    headlineLarge = Base.headlineLarge.copy(fontWeight = FontWeight.SemiBold, letterSpacing = (-0.5).sp),
    headlineMedium = Base.headlineMedium.copy(fontWeight = FontWeight.SemiBold, letterSpacing = (-0.25).sp),
    titleMedium = Base.titleMedium.copy(fontWeight = FontWeight.Medium),
)

/** Large clock-face numerals. */
val TimeStyle = TextStyle(fontSize = 44.sp, fontWeight = FontWeight.Light, letterSpacing = (-1).sp)

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) Dark else Light,
        typography = AppTypography,
    ) {
        // Root surface supplies background and default content colors to every screen.
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background, content = content)
    }
}
