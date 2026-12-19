package com.sajith.myfinance.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = Color(0xFF0277BD),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFCDE5FF),
    onPrimaryContainer = Color(0xFF001D32),
    secondary = Color(0xFF51606F),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD5E4F6),
    onSecondaryContainer = Color(0xFF0E1D2A),
    tertiary = Color(0xFF006875),
    onTertiary = Color.White,
    background = Color(0xFFF6F9FC),
    onBackground = Color(0xFF171C20),
    surface = Color(0xFFF6F9FC),
    onSurface = Color(0xFF171C20),
    surfaceVariant = Color(0xFFDEE3EA),
    onSurfaceVariant = Color(0xFF4A545C),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color.White,
    surfaceContainer = Color(0xFFEBF0F5),
    surfaceContainerHigh = Color(0xFFF0F4F8),
    surfaceContainerHighest = Color(0xFFDFE5EB),
    outline = Color(0xFF72787E),
    outlineVariant = Color(0xFFC6CCD2),
    inverseSurface = Color(0xFF2C3135),
    inverseOnSurface = Color(0xFFEDF1F6),
    inversePrimary = Color(0xFF8FCDFF)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF8FCDFF),
    onPrimary = Color(0xFF00344F),
    primaryContainer = Color(0xFF004B70),
    onPrimaryContainer = Color(0xFFCDE5FF),
    secondary = Color(0xFFB9C8D9),
    onSecondary = Color(0xFF23323F),
    secondaryContainer = Color(0xFF3A4856),
    onSecondaryContainer = Color(0xFFD5E4F6),
    tertiary = Color(0xFF82D3E1),
    onTertiary = Color(0xFF00363E),
    background = Color(0xFF101418),
    onBackground = Color(0xFFE1E6EB),
    surface = Color(0xFF101418),
    onSurface = Color(0xFFE1E6EB),
    surfaceVariant = Color(0xFF41484E),
    onSurfaceVariant = Color(0xFFB4BEC6),
    surfaceContainerLowest = Color(0xFF0B0F12),
    surfaceContainerLow = Color(0xFF1B2025),
    surfaceContainer = Color(0xFF1B2025),
    surfaceContainerHigh = Color(0xFF262B30),
    surfaceContainerHighest = Color(0xFF31363B),
    outline = Color(0xFF8B9299),
    outlineVariant = Color(0xFF41484E),
    inverseSurface = Color(0xFFE1E6EB),
    inverseOnSurface = Color(0xFF2C3135),
    inversePrimary = Color(0xFF00639B)
)

/** Colours with a meaning of their own in this app. */
@Immutable
data class MoneyColors(
    val income: Color,
    val expense: Color,
    /** Used up 90% of a budget. */
    val warning: Color,
    // Not green and red: people who are colour-blind must be able to tell the chart's bars apart
    val chartIncome: Color,
    val chartExpense: Color
)

private val LightMoney = MoneyColors(
    income = Color(0xFF2E7D32),
    expense = Color(0xFFC62828),
    warning = Color(0xFF9A5B00),
    chartIncome = Color(0xFF257DE0),
    chartExpense = Color(0xFFF47230)
)

private val DarkMoney = MoneyColors(
    income = Color(0xFF81C784),
    expense = Color(0xFFFF9E94),
    warning = Color(0xFFFFB95C),
    chartIncome = Color(0xFF338CED),
    chartExpense = Color(0xFFE76624)
)

private val LocalMoneyColors = staticCompositionLocalOf { LightMoney }

val MaterialTheme.money: MoneyColors
    @Composable get() = LocalMoneyColors.current

@Composable
fun MyFinanceTheme(content: @Composable () -> Unit) {
    // The theme chosen in Settings is already part of this (see MyFinanceApp.applyTheme)
    val isDark = isSystemInDarkTheme()
    CompositionLocalProvider(LocalMoneyColors provides if (isDark) DarkMoney else LightMoney) {
        MaterialTheme(colorScheme = if (isDark) DarkColors else LightColors, content = content)
    }
}
