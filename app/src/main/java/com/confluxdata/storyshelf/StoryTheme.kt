package com.confluxdata.storyshelf

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.sp

@Composable internal fun StoryTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val colors = if (dark) darkColorScheme(
        primary = Color(0xFF88D3C3), onPrimary = Color(0xFF12342F),
        primaryContainer = Color(0xFF2D4544), onPrimaryContainer = Color(0xFF88D3C3),
        background = Color(0xFF172A2B), onBackground = Color(0xFFEEF1E9),
        surface = Color(0xFF172A2B), onSurface = Color(0xFFEEF1E9),
        surfaceContainerLow = Color(0xFF203538), surfaceContainer = Color(0xFF203538),
        surfaceContainerHigh = Color(0xFF2D4544), surfaceVariant = Color(0xFF2D4544),
        onSurfaceVariant = Color(0xFFB9CCC3), outline = Color(0xFF849C96),
        secondaryContainer = Color(0xFF4B4266), onSecondaryContainer = Color(0xFFF7EFE0),
        tertiaryContainer = Color(0xFF695522), onTertiaryContainer = Color(0xFFF7EFE0),
    ) else lightColorScheme(
        primary = Color(0xFF176B63), onPrimary = Color.White,
        primaryContainer = Color(0xFFE7EFEB), onPrimaryContainer = Color(0xFF176B63),
        background = Color(0xFFFFF8EE), onBackground = Color(0xFF243447),
        surface = Color(0xFFFFF8EE), onSurface = Color(0xFF243447),
        surfaceContainerLow = Color(0xFFFFFDFA), surfaceContainer = Color(0xFFFFFDFA),
        surfaceContainerHigh = Color(0xFFE7EFEB), surfaceVariant = Color(0xFFE7EFEB),
        onSurfaceVariant = Color(0xFF536760), outline = Color(0xFF6D8580),
        secondaryContainer = Color(0xFFDCD6F7), onSecondaryContainer = Color(0xFF243447),
        tertiaryContainer = Color(0xFFF4C95D), onTertiaryContainer = Color(0xFF243447),
    )
    MaterialTheme(colorScheme = colors, typography = Typography(
        headlineLarge = TextStyle(fontFamily = FontFamily.Serif, fontSize = 30.sp, lineHeight = 37.sp),
        headlineMedium = TextStyle(fontFamily = FontFamily.Serif, fontSize = 26.sp, lineHeight = 33.sp),
        titleLarge = TextStyle(fontFamily = FontFamily.Serif, fontSize = 22.sp, lineHeight = 28.sp),
    ), content = content)
}

@Composable internal fun storyAccent(index: Int): Color {
    val light = listOf(0xFFF2AA91, 0xFFDCD6F7, 0xFFF4C95D)
    val dark = listOf(0xFF714A3C, 0xFF4B4266, 0xFF695522)
    return Color((if (isSystemInDarkTheme()) dark else light)[Math.floorMod(index, 3)])
}
