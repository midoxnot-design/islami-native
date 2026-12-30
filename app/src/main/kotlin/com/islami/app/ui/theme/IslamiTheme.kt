package com.islami.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object IslamiPalette {
    // Aged Parchment Light Theme
    val ParchmentBg = Color(0xFFD8C39C)
    val ParchmentSurface = Color(0xFFE5D4B3)
    val ParchmentHighlight = Color(0xFFCCB488)
    val ParchmentBorder = Color(0xFFB59B6D)
    val PrimaryEmerald = Color(0xFF145A47)
    val AntiqueGold = Color(0xFFD4AE5F)
    val InkBrown = Color(0xFF443409)
    val MutedInkBrown = Color(0xFF544212)

    // Obsidian Gold Dark Theme
    val DarkBg = Color(0xFF111318)
    val DarkSurface = Color(0xFF181B22)
    val DarkHighlight = Color(0xFF222731)
    val DarkBorder = Color(0xFF303643)
    val DarkGoldText = Color(0xFFEBD292)
    val DarkGoldAccent = Color(0xFFDFBC6E)
    val DarkMutedGold = Color(0xFFBCA36A)
}

private val LightColors = lightColorScheme(
    primary = IslamiPalette.PrimaryEmerald,
    onPrimary = Color.White,
    secondary = IslamiPalette.AntiqueGold,
    onSecondary = IslamiPalette.InkBrown,
    background = IslamiPalette.ParchmentBg,
    onBackground = IslamiPalette.InkBrown,
    surface = IslamiPalette.ParchmentSurface,
    onSurface = IslamiPalette.InkBrown,
    surfaceVariant = IslamiPalette.ParchmentHighlight,
    onSurfaceVariant = IslamiPalette.MutedInkBrown,
    outline = IslamiPalette.ParchmentBorder
)

private val DarkColors = darkColorScheme(
    primary = IslamiPalette.DarkGoldAccent,
    onPrimary = IslamiPalette.DarkBg,
    secondary = IslamiPalette.PrimaryEmerald,
    onSecondary = Color.White,
    background = IslamiPalette.DarkBg,
    onBackground = IslamiPalette.DarkGoldText,
    surface = IslamiPalette.DarkSurface,
    onSurface = IslamiPalette.DarkGoldText,
    surfaceVariant = IslamiPalette.DarkHighlight,
    onSurfaceVariant = IslamiPalette.DarkMutedGold,
    outline = IslamiPalette.DarkBorder
)

@Composable
fun IslamiTheme(darkTheme: Boolean, content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content
    )
}
