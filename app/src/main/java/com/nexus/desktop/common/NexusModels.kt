package com.nexus.desktop.common

import androidx.compose.runtime.Immutable

enum class BuiltinAppId(
    val id: String,
    val defaultTitle: String,
    val category: AppCategory,
    val defaultWidthFraction: Float = 0.92f,
    val defaultHeightFraction: Float = 0.72f
) {
    TERMINAL("terminal", "Terminal", AppCategory.SYSTEM, 0.94f, 0.68f),
    NOTES("notes", "Notes", AppCategory.PRODUCTIVITY, 0.92f, 0.72f),
    SYSTEM_MONITOR("monitor", "System Monitor", AppCategory.SYSTEM, 0.92f, 0.72f),
    CLOCK("clock", "Clock", AppCategory.UTILITIES, 0.90f, 0.68f),
    FILE_MANAGER("files", "Files", AppCategory.SYSTEM, 0.94f, 0.74f),
    CODE_STUDIO("codestudio", "Code Studio", AppCategory.DEVELOPMENT, 0.96f, 0.78f),
    CALCULATOR("calculator", "Calculator", AppCategory.UTILITIES, 0.84f, 0.66f),
    CALENDAR("calendar", "Calendar", AppCategory.PRODUCTIVITY, 0.92f, 0.70f),
    MUSIC_PLAYER("music", "Music Player", AppCategory.MEDIA, 0.90f, 0.66f),
    IMAGE_VIEWER("images", "Image Viewer", AppCategory.MEDIA, 0.92f, 0.72f),
    SETTINGS("settings", "Settings", AppCategory.SYSTEM, 0.94f, 0.76f)
}

enum class AppCategory(val label: String) {
    SYSTEM("System"),
    DEVELOPMENT("Development"),
    PRODUCTIVITY("Productivity"),
    MEDIA("Media"),
    UTILITIES("Utilities"),
    ANDROID("Android Apps")
}

enum class AnimationPreset(val label: String) {
    OFF("Off"),
    REDUCED("Reduced"),
    NORMAL("Normal"),
    HIGH("High")
}

enum class DockPosition(val label: String) {
    BOTTOM("Bottom"),
    LEFT("Left"),
    RIGHT("Right")
}

enum class WindowSnapZone {
    NONE,
    LEFT_HALF,
    RIGHT_HALF,
    MAXIMIZE
}

@Immutable
data class WindowBounds(
    val xDp: Float,
    val yDp: Float,
    val widthDp: Float,
    val heightDp: Float
)

@Immutable
data class DesktopWindow(
    val windowId: String,
    val appId: BuiltinAppId,
    val title: String,
    val xDp: Float,
    val yDp: Float,
    val widthDp: Float,
    val heightDp: Float,
    val isMinimized: Boolean = false,
    val isMaximized: Boolean = false,
    val zIndex: Int = 1,
    val launchArg: String? = null
)

@Immutable
data class DesktopShortcut(
    val id: String,
    val label: String,
    val builtinAppId: BuiltinAppId? = null,
    val androidPackageName: String? = null,
    val workspaceIndex: Int = 0,
    val order: Int = 0,
    val customIconUri: String? = null
)

enum class WidgetType(val title: String, val defaultWidthCols: Int, val defaultHeightRows: Int) {
    DIGITAL_CLOCK("Digital Clock", 2, 1),
    ANALOG_CLOCK("Analog Clock", 1, 1),
    CALENDAR("Calendar", 2, 2),
    NOTES("Quick Notes", 2, 2),
    BATTERY("Battery", 1, 1),
    STORAGE("Storage", 1, 1),
    MEMORY_MONITOR("Memory Monitor", 2, 1),
    WEATHER("Weather", 2, 1),
    MUSIC_PLAYER("Music Player", 2, 1),
    SYSTEM_INFO("System Info", 2, 1)
}

@Immutable
data class DesktopWidget(
    val id: String,
    val type: WidgetType,
    val workspaceIndex: Int = 0,
    val xDp: Float = 16f,
    val yDp: Float = 16f,
    val widthDp: Float = 300f,
    val heightDp: Float = 136f,
    val alpha: Float = 0.86f,
    val compactMode: Boolean = false,
    val customTitle: String = "",
    val configValue: String = ""
)

@Immutable
data class DesktopThemeConfig(
    val id: String = "nexus_midnight",
    val name: String = "NEXUS Midnight",
    val accentColorHex: Long = 0xFF3B82F6L,
    val surfaceColorHex: Long = 0xFF10192DL,
    val backgroundColorHex: Long = 0xFF050811L,
    val windowAlpha: Float = 0.94f,
    val windowBorderWidthDp: Float = 1.2f,
    val windowCornerRadiusDp: Float = 14f,
    val dockAlpha: Float = 0.88f,
    val dockPosition: DockPosition = DockPosition.BOTTOM,
    val fontPreset: String = "Space Grotesk",
    val wallpaperId: String = "builtin:nexus_wave",
    val iconSizeDp: Int = 52,
    val showIconLabels: Boolean = true,
    val gridColumns: Int = 4
)

@Immutable
data class TerminalSettings(
    val fontSizeSp: Int = 13,
    val themeName: String = "Nexus Navy",
    val maxHistoryLines: Int = 250,
    val externalTerminalPackage: String = "com.termux"
)

@Immutable
data class CodeStudioSettings(
    val fontSizeSp: Int = 13,
    val themeName: String = "Nexus Dark",
    val autoIndent: Boolean = true,
    val showLineNumbers: Boolean = true,
    val tabSize: Int = 4,
    val remoteRunnerUrl: String = ""
)

@Immutable
data class DesktopSettings(
    val animationPreset: AnimationPreset = AnimationPreset.NORMAL,
    val workspaceCount: Int = 3,
    val activeWorkspace: Int = 0,
    val rememberWindowPositions: Boolean = true,
    val lowRamPerformanceMode: Boolean = false,
    val showSecondsInStatusBar: Boolean = false,
    val showStatusBarRam: Boolean = true,
    val confirmDestructiveActions: Boolean = true,
    val showHiddenFiles: Boolean = false,
    val enableDesktopNotifications: Boolean = true,
    val lockDesktopLayout: Boolean = false,
    val terminalSettings: TerminalSettings = TerminalSettings(),
    val codeStudioSettings: CodeStudioSettings = CodeStudioSettings()
)

@Immutable
data class NoteDocument(
    val id: String,
    val title: String,
    val content: String,
    val updatedAtMillis: Long,
    val isPinned: Boolean = false
)

@Immutable
data class CalendarEvent(
    val id: String,
    val title: String,
    val dateIso: String, // yyyy-MM-dd
    val timeText: String,
    val notes: String = "",
    val hasReminder: Boolean = false
)

@Immutable
data class DesktopNotification(
    val id: String,
    val title: String,
    val message: String,
    val source: String,
    val timestampMillis: Long,
    val isSystemMirrored: Boolean = false
)

@Immutable
data class InstalledAppInfo(
    val packageName: String,
    val label: String,
    val category: AppCategory,
    val isSystemApp: Boolean = false
)

@Immutable
data class MusicTrack(
    val id: String,
    val title: String,
    val artist: String,
    val uriString: String,
    val durationMs: Long = 0L,
    val isBuiltInSynth: Boolean = false
)
