package com.parksh.budgetmanage.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** 수입·환불처럼 돈이 들어온 금액 */
val IncomeColor = Color(0xFF2F7BEA)

private val Green = Color(0xFF1F9D6B)

private val LightColors = lightColorScheme(
    primary = Green,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDDF5EA),
    onPrimaryContainer = Color(0xFF0B3D2A),
    secondaryContainer = Color(0xFFE6F2EC),
    onSecondaryContainer = Color(0xFF173A2C),
    background = Color(0xFFF6F7F9),
    onBackground = Color(0xFF191F28),
    surface = Color(0xFFF6F7F9),
    onSurface = Color(0xFF191F28),
    surfaceVariant = Color(0xFFEDEFF2),
    onSurfaceVariant = Color(0xFF6B7684),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color.White,
    surfaceContainer = Color.White,
    surfaceContainerHigh = Color(0xFFF2F4F6),
    outlineVariant = Color(0xFFE5E8EB),
    error = Color(0xFFE5484D),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF4CD39A),
    onPrimary = Color(0xFF00391F),
    primaryContainer = Color(0xFF123D2C),
    onPrimaryContainer = Color(0xFFC9F5E0),
    secondaryContainer = Color(0xFF1F2E27),
    onSecondaryContainer = Color(0xFFCFE9DC),
    background = Color(0xFF101214),
    onBackground = Color(0xFFE9ECEF),
    surface = Color(0xFF101214),
    onSurface = Color(0xFFE9ECEF),
    surfaceVariant = Color(0xFF22262B),
    onSurfaceVariant = Color(0xFF9AA3AD),
    surfaceContainerLowest = Color(0xFF181B1F),
    surfaceContainerLow = Color(0xFF181B1F),
    surfaceContainer = Color(0xFF1B1F23),
    surfaceContainerHigh = Color(0xFF22262B),
    outlineVariant = Color(0xFF2C3136),
    error = Color(0xFFFF6B6B),
)

private val AppTypography = Typography().let { t ->
    t.copy(
        headlineLarge = t.headlineLarge.copy(fontWeight = FontWeight.Bold, fontSize = 32.sp, letterSpacing = (-0.5).sp),
        headlineSmall = t.headlineSmall.copy(fontWeight = FontWeight.Bold),
        titleLarge = t.titleLarge.copy(fontWeight = FontWeight.Bold),
        titleMedium = t.titleMedium.copy(fontWeight = FontWeight.SemiBold),
        titleSmall = t.titleSmall.copy(fontWeight = FontWeight.SemiBold),
        bodyLarge = t.bodyLarge.copy(fontSize = 16.sp),
        labelLarge = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Medium),
    )
}

private val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
)

@Composable
fun BudgetTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors,
        typography = AppTypography,
        shapes = AppShapes,
        content = content,
    )
}
