package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.example.data.local.HudThemeStyle

val LocalHudPalette = staticCompositionLocalOf { HudThemeStyle.CYBER_CYAN }

private fun jarvisColorSchemeFor(style: HudThemeStyle) = darkColorScheme(
    primary = style.accentColor,
    onPrimary = Color(0xFF040812),
    primaryContainer = style.surfaceVariantTint,
    onPrimaryContainer = style.accentLight,
    secondary = style.secondaryColor,
    onSecondary = Color(0xFF040812),
    secondaryContainer = style.surfaceVariantTint,
    onSecondaryContainer = JarvisTextPrimary,
    tertiary = JarvisGreen,
    onTertiary = Color(0xFF002111),
    background = style.backgroundTint,
    onBackground = JarvisTextPrimary,
    surface = style.surfaceTint,
    onSurface = JarvisTextPrimary,
    surfaceVariant = style.surfaceVariantTint,
    onSurfaceVariant = JarvisTextSecondary,
    outline = style.borderTint,
    error = JarvisRed,
    onError = Color.White
)

@Composable
fun JarvisTheme(
    hudThemeStyle: HudThemeStyle = HudThemeStyle.CYBER_CYAN,
    content: @Composable () -> Unit
) {
    CompositionLocalProvider(LocalHudPalette provides hudThemeStyle) {
        MaterialTheme(
            colorScheme = jarvisColorSchemeFor(hudThemeStyle),
            typography = Typography,
            content = content
        )
    }
}
