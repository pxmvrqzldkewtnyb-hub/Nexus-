package com.nexus.desktop.customization

import com.nexus.desktop.common.DesktopThemeConfig
import com.nexus.desktop.common.DockPosition

object ThemePresets {
    val NexusMidnight = DesktopThemeConfig(
        id = "nexus_midnight",
        name = "NEXUS Midnight",
        accentColorHex = 0xFF3B82F6L,
        surfaceColorHex = 0xFF10192DL,
        backgroundColorHex = 0xFF050811L,
        windowAlpha = 0.94f,
        windowBorderWidthDp = 1.2f,
        windowCornerRadiusDp = 14f,
        dockAlpha = 0.88f,
        dockPosition = DockPosition.BOTTOM,
        fontPreset = "Space Grotesk",
        wallpaperId = "builtin:nexus_wave",
        iconSizeDp = 52,
        showIconLabels = true,
        gridColumns = 4
    )

    val ObsidianCyan = DesktopThemeConfig(
        id = "obsidian_cyan",
        name = "Obsidian Cyan",
        accentColorHex = 0xFF06B6D4L,
        surfaceColorHex = 0xFF0C1424L,
        backgroundColorHex = 0xFF03060DL,
        windowAlpha = 0.92f,
        windowBorderWidthDp = 1.4f,
        windowCornerRadiusDp = 12f,
        dockAlpha = 0.84f,
        dockPosition = DockPosition.BOTTOM,
        fontPreset = "JetBrains Mono",
        wallpaperId = "builtin:obsidian_grid",
        iconSizeDp = 50,
        showIconLabels = true,
        gridColumns = 4
    )

    val ArchCobalt = DesktopThemeConfig(
        id = "arch_cobalt",
        name = "Arch Cobalt",
        accentColorHex = 0xFF2563EBL,
        surfaceColorHex = 0xFF0F172AL,
        backgroundColorHex = 0xFF020617L,
        windowAlpha = 0.96f,
        windowBorderWidthDp = 1.5f,
        windowCornerRadiusDp = 8f,
        dockAlpha = 0.90f,
        dockPosition = DockPosition.BOTTOM,
        fontPreset = "Inter",
        wallpaperId = "builtin:cobalt_gradient",
        iconSizeDp = 48,
        showIconLabels = true,
        gridColumns = 4
    )

    val NordFrost = DesktopThemeConfig(
        id = "nord_frost",
        name = "Nord Frost",
        accentColorHex = 0xFF38BDF8L,
        surfaceColorHex = 0xFF1E293BL,
        backgroundColorHex = 0xFF0F172AL,
        windowAlpha = 0.95f,
        windowBorderWidthDp = 1.0f,
        windowCornerRadiusDp = 16f,
        dockAlpha = 0.86f,
        dockPosition = DockPosition.BOTTOM,
        fontPreset = "Space Grotesk",
        wallpaperId = "builtin:nord_aurora",
        iconSizeDp = 54,
        showIconLabels = true,
        gridColumns = 4
    )

    val BuiltInThemes: List<DesktopThemeConfig> = listOf(
        NexusMidnight,
        ObsidianCyan,
        ArchCobalt,
        NordFrost
    )

    val AccentSwatches: List<Pair<String, Long>> = listOf(
        "Electric Blue" to 0xFF3B82F6L,
        "Cyan Pulse" to 0xFF06B6D4L,
        "Cobalt" to 0xFF2563EBL,
        "Sky Frost" to 0xFF38BDF8L,
        "Emerald" to 0xFF10B981L,
        "Indigo" to 0xFF6366F1L,
        "Amber" to 0xFFF59E0BL,
        "Crimson" to 0xFFEF4444L
    )

    val BuiltInWallpapers: List<Pair<String, String>> = listOf(
        "builtin:nexus_wave" to "NEXUS Wave",
        "builtin:obsidian_grid" to "Obsidian Grid",
        "builtin:cobalt_gradient" to "Midnight Cobalt",
        "builtin:nord_aurora" to "Nordic Aurora",
        "builtin:deep_black" to "Pure OLED Black"
    )
}
