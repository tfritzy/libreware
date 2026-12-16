package io.libreware.plainfastingtimer.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private val Light = lightColorScheme(
    primary = Color(0xFF1D7A6A),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD5EFE9),
    onPrimaryContainer = Color(0xFF06302A),
    secondaryContainer = Color(0xFFEAEDEB),
    onSecondaryContainer = Color(0xFF1A1C1B),
    tertiaryContainer = Color(0xFFD5EFE9),
    onTertiaryContainer = Color(0xFF06302A),
    background = Color(0xFFF9FAF9),
    onBackground = Color(0xFF1A1C1B),
    surface = Color(0xFFF9FAF9),
    onSurface = Color(0xFF1A1C1B),
    surfaceVariant = Color(0xFFE6E9E7),
    onSurfaceVariant = Color(0xFF636866),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF3F5F4),
    surfaceContainer = Color(0xFFEFF1F0),
    surfaceContainerHigh = Color(0xFFEBEDEC),
    surfaceContainerHighest = Color(0xFFE5E8E6),
    outline = Color(0xFFC9CDCB),
    outlineVariant = Color(0xFFDFE2E0),
    error = Color(0xFFC62828),
)

private val Dark = darkColorScheme(
    primary = Color(0xFF63CBB6),
    onPrimary = Color(0xFF00201B),
    primaryContainer = Color(0xFF0F3D35),
    onPrimaryContainer = Color(0xFFBFEDE3),
    secondaryContainer = Color(0xFF282B2A),
    onSecondaryContainer = Color(0xFFE8ECEA),
    tertiaryContainer = Color(0xFF0F3D35),
    onTertiaryContainer = Color(0xFFBFEDE3),
    background = Color(0xFF0E1010),
    onBackground = Color(0xFFE8ECEA),
    surface = Color(0xFF0E1010),
    onSurface = Color(0xFFE8ECEA),
    surfaceVariant = Color(0xFF232625),
    onSurfaceVariant = Color(0xFF99A09D),
    surfaceContainerLowest = Color(0xFF090B0A),
    surfaceContainerLow = Color(0xFF151817),
    surfaceContainer = Color(0xFF191C1B),
    surfaceContainerHigh = Color(0xFF1E2120),
    surfaceContainerHighest = Color(0xFF252827),
    outline = Color(0xFF434846),
    outlineVariant = Color(0xFF2C302E),
    error = Color(0xFFFF8A80),
)

private val Base = Typography()
private val AppTypography = Base.copy(
    headlineLarge = Base.headlineLarge.copy(fontWeight = FontWeight.SemiBold, letterSpacing = (-0.5).sp),
    headlineMedium = Base.headlineMedium.copy(fontWeight = FontWeight.SemiBold, letterSpacing = (-0.25).sp),
    titleMedium = Base.titleMedium.copy(fontWeight = FontWeight.Medium),
)

val ClockStyle = TextStyle(fontSize = 52.sp, fontWeight = FontWeight.Light, letterSpacing = (-1).sp)
val StatStyle = TextStyle(fontSize = 24.sp, fontWeight = FontWeight.Normal, letterSpacing = (-0.25).sp)

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) Dark else Light,
        typography = AppTypography,
    ) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background, content = content)
    }
}
