package com.deskaod.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.deskaod.app.data.AodThemeMode
import com.deskaod.app.data.TransitOperator

data class DeskPalette(
    val background: Color,
    val ambientGlowTop: Color,
    val ambientGlowBottom: Color,
    val cardBackground: Color,
    val cardBorder: Color,
    val pillBackground: Color,
    val pillBorder: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val accentBlue: Color,
    val accentCyan: Color,
    val accentAmber: Color,
    val accentGreen: Color,
    val accentRed: Color,
    val warningBg: Color,
    val warningText: Color,
    val divider: Color
)

fun deskPaletteFor(mode: AodThemeMode): DeskPalette = when (mode) {
    AodThemeMode.AMBIENT_GLASS -> DeskPalette(
        background = Color(0xFF070C1A),
        ambientGlowTop = Color(0xFF213A6E),
        ambientGlowBottom = Color(0xFF132A4A),
        cardBackground = Color(0xCC131E36),
        cardBorder = Color(0x2E93C5FD),
        pillBackground = Color(0xB8182542),
        pillBorder = Color(0x3360A5FA),
        textPrimary = Color(0xFFF8FAFC),
        textSecondary = Color(0xFFCBD5E1),
        textMuted = Color(0xFF8AA0C2),
        accentBlue = Color(0xFF60A5FA),
        accentCyan = Color(0xFF22D3EE),
        accentAmber = Color(0xFFFBBF24),
        accentGreen = Color(0xFF34D399),
        accentRed = Color(0xFFF87171),
        warningBg = Color(0x33F59E0B),
        warningText = Color(0xFFFDE68A),
        divider = Color(0x2294A3B8)
    )
    AodThemeMode.OLED_PURE_BLACK -> DeskPalette(
        background = Color(0xFF000000),
        ambientGlowTop = Color(0xFF000000),
        ambientGlowBottom = Color(0xFF000000),
        cardBackground = Color(0xFF05060A),
        cardBorder = Color(0x22FFFFFF),
        pillBackground = Color(0xFF090B10),
        pillBorder = Color(0x1EFFFFFF),
        textPrimary = Color(0xFFE5E7EB),
        textSecondary = Color(0xFFA1A1AA),
        textMuted = Color(0xFF6B7280),
        accentBlue = Color(0xFF60A5FA),
        accentCyan = Color(0xFF2DD4BF),
        accentAmber = Color(0xFFF59E0B),
        accentGreen = Color(0xFF10B981),
        accentRed = Color(0xFFEF4444),
        warningBg = Color(0x22F59E0B),
        warningText = Color(0xFFFCD34D),
        divider = Color(0x18FFFFFF)
    )
}

fun operatorBadgeColor(operator: TransitOperator): Color = when (operator) {
    TransitOperator.KMB -> Color(0xFFDC2626)   // KMB Red
    TransitOperator.CTB -> Color(0xFFD97706)   // Citybus Amber-Gold
    TransitOperator.GMB -> Color(0xFF059669)   // HK Green Minibus Emerald
}

fun operatorAccentBarColor(operator: TransitOperator): Color = when (operator) {
    TransitOperator.KMB -> Color(0xFFF87171)
    TransitOperator.CTB -> Color(0xFFFBBF24)
    TransitOperator.GMB -> Color(0xFF34D399)
}

private val DarkMaterialScheme = darkColorScheme(
    primary = Color(0xFF60A5FA),
    secondary = Color(0xFF34D399),
    tertiary = Color(0xFFFBBF24),
    background = Color(0xFF070C1A),
    surface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFF1E293B),
    onPrimary = Color(0xFF061024),
    onBackground = Color(0xFFF8FAFC),
    onSurface = Color(0xFFF8FAFC),
    onSurfaceVariant = Color(0xFFCBD5E1)
)

@Composable
fun DeskAodTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkMaterialScheme,
        content = content
    )
}
