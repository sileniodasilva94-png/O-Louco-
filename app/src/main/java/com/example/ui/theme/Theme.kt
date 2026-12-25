package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape
import com.example.config.HologramThemePalette

private val RaphaelShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp)
)

@Composable
fun RaphaelTheme(
    palette: HologramThemePalette = HologramThemePalette.CYAN_CORE,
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

    val colorScheme = darkColorScheme(
        primary = accent,
        onPrimary = bgColor,
        primaryContainer = accent.copy(alpha = 0.16f),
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

    MaterialTheme(
        colorScheme = colorScheme,
        typography = RaphaelTypography,
        shapes = RaphaelShapes,
        content = content
    )
}
