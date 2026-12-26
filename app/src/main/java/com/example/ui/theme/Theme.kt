package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape
import com.example.config.HologramThemePalette

import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.Typography

private val RaphaelShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp)
)

private fun scaledTypography(base: Typography, factor: Float): Typography = if (factor == 1f) base else {
    Typography(
        displayLarge = base.displayLarge.copy(fontSize = base.displayLarge.fontSize * factor),
        displayMedium = base.displayMedium.copy(fontSize = base.displayMedium.fontSize * factor),
        displaySmall = base.displaySmall.copy(fontSize = base.displaySmall.fontSize * factor),
        headlineLarge = base.headlineLarge.copy(fontSize = base.headlineLarge.fontSize * factor),
        headlineMedium = base.headlineMedium.copy(fontSize = base.headlineMedium.fontSize * factor),
        headlineSmall = base.headlineSmall.copy(fontSize = base.headlineSmall.fontSize * factor),
        titleLarge = base.titleLarge.copy(fontSize = base.titleLarge.fontSize * factor),
        titleMedium = base.titleMedium.copy(fontSize = base.titleMedium.fontSize * factor),
        titleSmall = base.titleSmall.copy(fontSize = base.titleSmall.fontSize * factor),
        bodyLarge = base.bodyLarge.copy(fontSize = base.bodyLarge.fontSize * factor),
        bodyMedium = base.bodyMedium.copy(fontSize = base.bodyMedium.fontSize * factor),
        bodySmall = base.bodySmall.copy(fontSize = base.bodySmall.fontSize * factor),
        labelLarge = base.labelLarge.copy(fontSize = base.labelLarge.fontSize * factor),
        labelMedium = base.labelMedium.copy(fontSize = base.labelMedium.fontSize * factor),
        labelSmall = base.labelSmall.copy(fontSize = base.labelSmall.fontSize * factor)
    )
}

@Composable
fun RaphaelTheme(
    palette: HologramThemePalette = HologramThemePalette.CYAN_CORE,
    darkModeEnabled: Boolean = true,
    largeTextEnabled: Boolean = false,
    content: @Composable () -> Unit
) {
    val accent = when (palette) {
        HologramThemePalette.CYAN_CORE -> HoloCyan
        HologramThemePalette.ABYSSAL_SAPPHIRE -> HoloSapphire
        HologramThemePalette.MYSTERY_VIOLET -> HoloViolet
        HologramThemePalette.EMERALD_MATRIX -> HoloEmerald
        HologramThemePalette.SAVANNA_GOLD -> HoloAmber
        HologramThemePalette.ATLAS_OCEAN -> Color(0xFF0EA5E9)
        HologramThemePalette.TERRA_RUBY -> HoloCrimson
        HologramThemePalette.BIJAGOS_TEAL -> Color(0xFF14B8A6)
        HologramThemePalette.CHATGPT_DARK -> Color(0xFF10A37F)
        HologramThemePalette.AMBER_JARVIS -> Color(0xFFFBBF24)
    }
    val colorScheme = if (darkModeEnabled) {
        val bgColor = when (palette) {
            HologramThemePalette.CHATGPT_DARK -> Color(0xFF121212)
            else -> AbyssalVoid
        }
        val surfaceColor = when (palette) {
            HologramThemePalette.CHATGPT_DARK -> Color(0xFF1A1A1A)
            else -> DeepSpaceSurface
        }
        val elevatedColor = when (palette) {
            HologramThemePalette.CHATGPT_DARK -> Color(0xFF242424)
            else -> ElevatedHoloSurface
        }
        darkColorScheme(
            primary = accent,
            onPrimary = bgColor,
            primaryContainer = accent.copy(alpha = 0.20f),
            onPrimaryContainer = TextPrimary,
            secondary = if (palette == HologramThemePalette.CHATGPT_DARK) Color(0xFF94A3B8) else HoloSapphire,
            onSecondary = bgColor,
            secondaryContainer = elevatedColor,
            onSecondaryContainer = TextPrimary,
            tertiary = HoloViolet,
            onTertiary = Color.White,
            background = bgColor,
            onBackground = TextPrimary,
            surface = surfaceColor,
            onSurface = TextPrimary,
            surfaceVariant = elevatedColor,
            onSurfaceVariant = TextSecondary,
            outline = if (palette == HologramThemePalette.CHATGPT_DARK) Color(0xFF333333) else HoloPanelBorder,
            error = HoloCrimson,
            onError = Color.White
        )
    } else {
        // High-contrast vibrant futuristic Light Mode
        val lightPrimary = when (palette) {
            HologramThemePalette.AMBER_JARVIS, HologramThemePalette.SAVANNA_GOLD -> Color(0xFFD97706)
            HologramThemePalette.CYAN_CORE, HologramThemePalette.ABYSSAL_SAPPHIRE -> Color(0xFF0284C7)
            HologramThemePalette.EMERALD_MATRIX, HologramThemePalette.CHATGPT_DARK -> Color(0xFF059669)
            HologramThemePalette.TERRA_RUBY -> Color(0xFFDC2626)
            HologramThemePalette.MYSTERY_VIOLET -> Color(0xFF7C3AED)
            else -> Color(0xFF0284C7)
        }
        lightColorScheme(
            primary = lightPrimary,
            onPrimary = Color.White,
            primaryContainer = lightPrimary.copy(alpha = 0.14f),
            onPrimaryContainer = Color(0xFF0F172A),
            secondary = Color(0xFF4F46E5),
            onSecondary = Color.White,
            secondaryContainer = Color(0xFFE0E7FF),
            onSecondaryContainer = Color(0xFF1E1B4B),
            tertiary = Color(0xFFD97706),
            onTertiary = Color.White,
            background = Color(0xFFF1F5F9),
            onBackground = Color(0xFF0F172A),
            surface = Color(0xFFFFFFFF),
            onSurface = Color(0xFF0F172A),
            surfaceVariant = Color(0xFFE2E8F0),
            onSurfaceVariant = Color(0xFF334155),
            outline = Color(0xFFCBD5E1),
            error = Color(0xFFDC2626),
            onError = Color.White
        )
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = scaledTypography(RaphaelTypography, if (largeTextEnabled) 1.18f else 1f),
        shapes = RaphaelShapes,
        content = content
    )
}
