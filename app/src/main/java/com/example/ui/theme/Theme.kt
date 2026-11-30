package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

@Composable
fun NexusDesktopTheme(
    accentColor: Color = NexusBluePrimary,
    surfaceColor: Color = NexusPanelNavy,
    backgroundColor: Color = NexusDeepBlack,
    fontPreset: String = "Space Grotesk",
    content: @Composable () -> Unit
) {
    val colorScheme = darkColorScheme(
        primary = accentColor,
        onPrimary = Color.White,
        primaryContainer = accentColor.copy(alpha = 0.22f),
        onPrimaryContainer = NexusTextPrimary,
        secondary = NexusCyanAccent,
        onSecondary = NexusDeepBlack,
        secondaryContainer = NexusSurfaceVariant,
        onSecondaryContainer = NexusTextPrimary,
        tertiary = NexusEmeraldSuccess,
        background = backgroundColor,
        onBackground = NexusTextPrimary,
        surface = surfaceColor,
        onSurface = NexusTextPrimary,
        surfaceVariant = NexusSurfaceVariant,
        onSurfaceVariant = NexusTextSecondary,
        outline = NexusBorderSlate,
        error = NexusRoseDanger,
        onError = Color.White
    )

    MaterialTheme(
        colorScheme = colorScheme,
        typography = buildNexusTypography(fontPreset),
        content = content
    )
}
