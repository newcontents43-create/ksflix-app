package com.krishna.ksflix.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val UkBlack = Color(0xFF000000)
val UkSurface = Color(0xFF0E0E0E)
val UkSurfaceElevated = Color(0xFF161616)
val UkBorder = Color(0xFF1F1F1F)
val UkRed = Color(0xFFE50914)
val UkRedDark = Color(0xFFB20710)
val UkTextPrimary = Color(0xFFFFFFFF)
val UkTextSecondary = Color(0xFFA3A3A3)
val UkTextMuted = Color(0xFF666666)
val UkGreen = Color(0xFF22C55E)

private val UkColorScheme = darkColorScheme(
    primary = UkRed,
    onPrimary = Color.White,
    secondary = UkRedDark,
    background = UkBlack,
    surface = UkSurface,
    surfaceVariant = UkSurfaceElevated,
    onBackground = UkTextPrimary,
    onSurface = UkTextPrimary,
    onSurfaceVariant = UkTextSecondary,
    outline = UkBorder
)

@Composable
fun KSFlixTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = UkColorScheme,
        content = content
    )
}

// --- Unified Liquid Glass Design Tokens (Pre-allocated for zero-jank scrolling) ---
val UkGlassBgBrush = Brush.verticalGradient(
    listOf(Color(0xAD1E2331), Color(0xD90B0E14))
)
val UkGlassElevatedBrush = Brush.verticalGradient(
    listOf(Color(0xE023293A), Color(0xF20B0D14))
)
val UkGlassChipBrush = Brush.verticalGradient(
    listOf(Color(0x9E242938), Color(0xC20D1017))
)
val UkGlassSubtleBrush = Brush.verticalGradient(
    listOf(Color(0x781B202D), Color(0xA8090B10))
)
val UkGlassActiveRedBrush = Brush.verticalGradient(
    listOf(Color(0xE0E50914), Color(0xBD9E060E))
)
val UkGlassSoftRedBrush = Brush.verticalGradient(
    listOf(Color(0x52E50914), Color(0x2899060E))
)
val UkGlassBorderBrush = Brush.verticalGradient(
    listOf(Color(0x4DFFFFFF), Color(0x16FFFFFF), Color(0x0AFFFFFF))
)
val UkGlassBorderStrongBrush = Brush.verticalGradient(
    listOf(Color(0x66FFFFFF), Color(0x22FFFFFF), Color(0x0CFFFFFF))
)
val UkGlassRedBorderBrush = Brush.verticalGradient(
    listOf(Color(0xCCFF6B73), Color(0x7AE50914), Color(0x26E50914))
)

fun Modifier.liquidGlass(
    radius: Dp = 18.dp,
    elevated: Boolean = false,
    accentRed: Boolean = false
): Modifier {
    val shape = RoundedCornerShape(radius)
    val bg = when {
        accentRed && !elevated -> UkGlassSoftRedBrush
        elevated -> UkGlassElevatedBrush
        else -> UkGlassBgBrush
    }
    val borderBrush = when {
        accentRed -> UkGlassRedBorderBrush
        elevated -> UkGlassBorderStrongBrush
        else -> UkGlassBorderBrush
    }
    return this
        .clip(shape)
        .background(bg, shape)
        .border(if (elevated) 1.dp else 0.85.dp, borderBrush, shape)
}

fun Modifier.liquidGlassSubtle(
    radius: Dp = 14.dp,
    accentRed: Boolean = false
): Modifier {
    val shape = RoundedCornerShape(radius)
    return this
        .clip(shape)
        .background(if (accentRed) UkGlassSoftRedBrush else UkGlassSubtleBrush, shape)
        .border(0.8.dp, if (accentRed) UkGlassRedBorderBrush else UkGlassBorderBrush, shape)
}

fun Modifier.liquidGlassChip(
    selected: Boolean = false,
    radius: Dp = 14.dp
): Modifier {
    val shape = RoundedCornerShape(radius)
    return this
        .clip(shape)
        .background(if (selected) UkGlassActiveRedBrush else UkGlassChipBrush, shape)
        .border(0.85.dp, if (selected) UkGlassRedBorderBrush else UkGlassBorderBrush, shape)
}

fun Modifier.liquidGlassCircle(accentRed: Boolean = false): Modifier =
    this
        .clip(CircleShape)
        .background(if (accentRed) UkGlassActiveRedBrush else UkGlassChipBrush, CircleShape)
        .border(0.9.dp, if (accentRed) UkGlassRedBorderBrush else UkGlassBorderBrush, CircleShape)
