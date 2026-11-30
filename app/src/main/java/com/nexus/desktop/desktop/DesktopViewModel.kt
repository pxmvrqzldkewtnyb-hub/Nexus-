package com.nexus.desktop.desktop

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.nexus.desktop.applications.AppCatalog
import com.nexus.desktop.common.AnimationPreset
import com.nexus.desktop.common.BuiltinAppId
import com.nexus.desktop.common.CalendarEvent
import com.nexus.desktop.common.CodeStudioSettings
import com.nexus.desktop.common.DesktopNotification
import com.nexus.desktop.common.DesktopSettings
import com.nexus.desktop.common.DesktopShortcut
import com.nexus.desktop.common.DesktopThemeConfig
import com.nexus.desktop.common.DesktopWidget
import com.nexus.desktop.common.DesktopWindow
import com.nexus.desktop.common.InstalledAppInfo
import com.nexus.desktop.common.NoteDocument
import com.nexus.desktop.common.WidgetType
import com.nexus.desktop.common.WindowSnapZone
import com.nexus.desktop.customization.ThemePresets
import com.nexus.desktop.monitor.SystemMetricsProvider
import com.nexus.desktop.monitor.SystemMetricsSnapshot
import com.nexus.desktop.storage.NexusStorageRepository
import com.nexus.desktop.windowmanager.WindowManagerController
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

data class NexusDesktopUiState(
    val isReady: Boolean = false,
    val bootOverlayVisible: Boolean = true,
    val themeConfig: DesktopThemeConfig = ThemePresets.NexusMidnight,
    val customThemes: List<DesktopThemeConfig> = emptyList(),
    val settings: DesktopSettings = DesktopSettings(),
    val shortcuts: List<DesktopShortcut> = emptyList(),
    val dockPins: List<String> = emptyList(),
    val widgets: List<DesktopWidget> = emptyList(),
    val windows: List<DesktopWindow> = emptyList(),
    val focusedWindowId: String? = null,
    val snapPreviewZone: WindowSnapZone = WindowSnapZone.NONE,
    val notes: List<NoteDocument> = emptyList(),
    val calendarEvents: List<CalendarEvent> = emptyList(),
    val notifications: List<DesktopNotification> = emptyList(),
    val terminalHistory: List<String> = emptyList(),
    val installedApps: List<InstalledAppInfo> = emptyList(),
    val favoriteIds: Set<String> = emptySet(),
    val recentIds: List<String> = emptyList(),
    val customIconMap: Map<String, String> = emptyMap(),
    val metrics: SystemMetricsSnapshot? = null,
    val nowMillis: Long = System.currentTimeMillis(),
    val startMenuOpen: Boolean = false,
    val notificationCenterOpen: Boolean = false,
    val contextMenuOpen: Boolean = false,
    val widgetEditMode: Boolean = false,
    val desktopWidthDp: Float = 360f,
    val desktopHeightDp: Float = 640f,
    val toastMessage: String? = null
)

class DesktopViewModel(application: Application) : AndroidViewModel(application) {

    val storage = NexusStorageRepository(application)
    private lateinit var wm: WindowManagerController

    private val _uiState = MutableStateFlow(
        NexusDesktopUiState(metrics = SystemMetricsProvider.capture(application))
    )
    val uiState: StateFlow<NexusDesktopUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            storage.initializeAndMigrate()
            val theme = storage.loadActiveTheme()
            val customThemes = storage.loadCustomThemes()
            val settings = storage.loadSettings()
            val shortcuts = storage.loadShortcuts()
            val dockPins = storage.loadDockPins()
            val widgets = storage.loadWidgets()
            val bounds = storage.loadWindowBounds()
            val notes = storage.loadNotes()
            val events = storage.loadCalendarEvents()
            val history = storage.loadTerminalHistory()
            val (favs, recs, icons) = storage.loadAppPreferences()

            wm = WindowManagerController(bounds)

            val apps = AppCatalog.loadInstalledLauncherApps(application)
            val showBoot = settings.animationPreset != AnimationPreset.OFF

            _uiState.update {
                it.copy(
                    isReady = true,
                    bootOverlayVisible = showBoot,
                    themeConfig = theme,
                    customThemes = customThemes,
                    settings = settings,
                    shortcuts = shortcuts,
                    dockPins = dockPins,
                    widgets = widgets,
                    notes = notes,
                    calendarEvents = events,
                    terminalHistory = history,
                    installedApps = apps,
                    favoriteIds = favs,
                    recentIds = recs,
                    customIconMap = icons,
                    notifications = listOf(
                        DesktopNotification(
                            id = "notif_boot",
                            title = "NEXUS Desktop Ready",
                            message = "Workspace initialized. Tap Start or long-press desktop to customize.",
                            source = "System",
                            timestampMillis = System.currentTimeMillis()
                        )
                    )
                )
            }

            if (showBoot) {
                delay(if (settings.animationPreset == AnimationPreset.REDUCED) 250 else 550)
                _uiState.update { it.copy(bootOverlayVisible = false) }
            }
        }

        // Periodic clock & lightweight telemetry ticker
        viewModelScope.launch {
            var tick = 0
            while (true) {
                delay(1000)
                tick++
                val shouldUpdateMetrics = tick % 4 == 0
                _uiState.update { st ->
                    st.copy(
                        nowMillis = System.currentTimeMillis(),
                        metrics = if (shouldUpdateMetrics) SystemMetricsProvider.capture(application) else st.metrics
                    )
                }
            }
        }
    }

    fun updateDesktopBounds(widthDp: Float, heightDp: Float) {
        if (widthDp > 0f && heightDp > 0f) {
            _uiState.update { it.copy(desktopWidthDp = widthDp, desktopHeightDp = heightDp) }
        }
    }

    fun openBuiltinApp(appId: BuiltinAppId, launchArg: String? = null, allowMultiple: Boolean = false) {
        val st = _uiState.value
        if (!::wm.isInitialized) wm = WindowManagerController()
        val (updated, focusedId) = wm.openOrFocusApp(
            currentWindows = st.windows,
            appId = appId,
            desktopWidthDp = st.desktopWidthDp,
            desktopHeightDp = st.desktopHeightDp,
            rememberPositions = st.settings.rememberWindowPositions,
            allowMultiple = allowMultiple,
            launchArg = launchArg
        )
        val newRecents = (listOf(appId.id) + st.recentIds.filterNot { it == appId.id }).take(10)
        _uiState.update {
            it.copy(
                windows = updated,
                focusedWindowId = focusedId,
                recentIds = newRecents,
                startMenuOpen = false,
                contextMenuOpen = false,
                notificationCenterOpen = false
            )
        }
        persistAppPrefs()
        persistWindowBounds()
    }

    fun openAndroidApp(packageName: String) {
        val ok = AppCatalog.launchAndroidApp(getApplication(), packageName)
        if (ok) {
            val st = _uiState.value
            val newRecents = (listOf(packageName) + st.recentIds.filterNot { it == packageName }).take(10)
            _uiState.update { it.copy(recentIds = newRecents, startMenuOpen = false, contextMenuOpen = false) }
            persistAppPrefs()
        } else {
            showToast("Unable to launch $packageName")
        }
    }

    fun focusWindow(windowId: String) {
        val updated = wm.focusWindow(_uiState.value.windows, windowId)
        _uiState.update { it.copy(windows = updated, focusedWindowId = windowId) }
    }

    fun minimizeWindow(windowId: String) {
        val updated = wm.minimizeWindow(_uiState.value.windows, windowId)
        val nextFocus = updated.filterNot { it.isMinimized }.maxByOrNull { it.zIndex }?.windowId
        _uiState.update { it.copy(windows = updated, focusedWindowId = nextFocus) }
    }

    fun toggleMaximizeWindow(windowId: String) {
        val st = _uiState.value
        val updated = wm.toggleMaximizeOrRestore(st.windows, windowId, st.desktopWidthDp, st.desktopHeightDp)
        _uiState.update { it.copy(windows = updated, focusedWindowId = windowId) }
    }

    fun closeWindow(windowId: String) {
        val updated = wm.closeWindow(_uiState.value.windows, windowId)
        val nextFocus = updated.filterNot { it.isMinimized }.maxByOrNull { it.zIndex }?.windowId
        _uiState.update { it.copy(windows = updated, focusedWindowId = nextFocus) }
        persistWindowBounds()
    }

    fun moveWindow(windowId: String, dxDp: Float, dyDp: Float) {
        val st = _uiState.value
        val (updated, snap) = wm.moveWindow(
            currentWindows = st.windows,
            windowId = windowId,
            dxDp = dxDp,
            dyDp = dyDp,
            desktopWidthDp = st.desktopWidthDp,
            desktopHeightDp = st.desktopHeightDp,
            rememberPositions = st.settings.rememberWindowPositions
        )
        _uiState.update { it.copy(windows = updated, snapPreviewZone = snap) }
    }

    fun endWindowDrag(windowId: String) {
        val st = _uiState.value
        val snap = st.snapPreviewZone
        val updated = if (snap != WindowSnapZone.NONE) {
            wm.applySnapZone(
                st.windows,
                windowId,
                snap,
                st.desktopWidthDp,
                st.desktopHeightDp,
                st.settings.rememberWindowPositions
            )
        } else st.windows
        _uiState.update { it.copy(windows = updated, snapPreviewZone = WindowSnapZone.NONE) }
        persistWindowBounds()
    }

    fun resizeWindow(windowId: String, dwDp: Float, dhDp: Float) {
        val st = _uiState.value
        val updated = wm.resizeWindow(
            st.windows,
            windowId,
            dwDp,
            dhDp,
            st.desktopWidthDp,
            st.desktopHeightDp,
            st.settings.rememberWindowPositions
        )
        _uiState.update { it.copy(windows = updated) }
    }

    private fun persistWindowBounds() {
        if (!::wm.isInitialized || !_uiState.value.settings.rememberWindowPositions) return
        viewModelScope.launch { storage.saveWindowBounds(wm.getRememberedBounds()) }
    }

    fun switchWorkspace(index: Int) {
        val max = _uiState.value.settings.workspaceCount - 1
        val target = index.coerceIn(0, max)
        updateSettings(_uiState.value.settings.copy(activeWorkspace = target))
    }

    fun toggleStartMenu(force: Boolean? = null) {
        _uiState.update {
            it.copy(
                startMenuOpen = force ?: !it.startMenuOpen,
                notificationCenterOpen = false,
                contextMenuOpen = false
            )
        }
    }

    fun toggleNotificationCenter(force: Boolean? = null) {
        _uiState.update {
            it.copy(
                notificationCenterOpen = force ?: !it.notificationCenterOpen,
                startMenuOpen = false,
                contextMenuOpen = false
            )
        }
    }

    fun toggleContextMenu(force: Boolean? = null) {
        _uiState.update {
            it.copy(
                contextMenuOpen = force ?: !it.contextMenuOpen,
                startMenuOpen = false,
                notificationCenterOpen = false
            )
        }
    }

    fun toggleWidgetEditMode(force: Boolean? = null) {
        _uiState.update { it.copy(widgetEditMode = force ?: !it.widgetEditMode, contextMenuOpen = false) }
    }

    fun updateTheme(theme: DesktopThemeConfig) {
        _uiState.update { it.copy(themeConfig = theme) }
        viewModelScope.launch { storage.saveActiveTheme(theme) }
    }

    fun saveCustomTheme(name: String) {
        val current = _uiState.value.themeConfig.copy(
            id = "custom_${UUID.randomUUID().toString().take(8)}",
            name = name
        )
        val updatedList = _uiState.value.customThemes + current
        _uiState.update { it.copy(themeConfig = current, customThemes = updatedList) }
        viewModelScope.launch {
            storage.saveActiveTheme(current)
            storage.saveCustomThemes(updatedList)
        }
        showToast("Saved theme '$name'")
    }

    fun deleteCustomTheme(id: String) {
        val updated = _uiState.value.customThemes.filterNot { it.id == id }
        val fallback = ThemePresets.NexusMidnight
        _uiState.update {
            it.copy(
                customThemes = updated,
                themeConfig = if (it.themeConfig.id == id) fallback else it.themeConfig
            )
        }
        viewModelScope.launch {
            storage.saveCustomThemes(updated)
            storage.saveActiveTheme(_uiState.value.themeConfig)
        }
    }

    fun updateSettings(settings: DesktopSettings) {
        val clamped = settings.copy(
            activeWorkspace = settings.activeWorkspace.coerceIn(0, (settings.workspaceCount - 1).coerceAtLeast(0))
        )
        _uiState.update { it.copy(settings = clamped) }
        viewModelScope.launch { storage.saveSettings(clamped) }
    }

    fun updateTerminalSettings(fontSizeSp: Int?, themeName: String?) {
        val cur = _uiState.value.settings
        val updated = cur.copy(
            terminalSettings = cur.terminalSettings.copy(
                fontSizeSp = fontSizeSp ?: cur.terminalSettings.fontSizeSp,
                themeName = themeName ?: cur.terminalSettings.themeName
            )
        )
        updateSettings(updated)
    }

    fun updateCodeStudioSettings(cs: CodeStudioSettings) {
        updateSettings(_uiState.value.settings.copy(codeStudioSettings = cs))
    }

    fun cycleAnimationPreset() {
        val values = AnimationPreset.entries
        val cur = _uiState.value.settings.animationPreset
        val next = values[(cur.ordinal + 1) % values.size]
        updateSettings(_uiState.value.settings.copy(animationPreset = next))
        showToast("Animations: ${next.label}")
    }

    fun saveNotes(notes: List<NoteDocument>) {
        _uiState.update { it.copy(notes = notes) }
        viewModelScope.launch { storage.saveNotes(notes) }
    }

    fun saveCalendarEvents(events: List<CalendarEvent>) {
        _uiState.update { it.copy(calendarEvents = events) }
        viewModelScope.launch { storage.saveCalendarEvents(events) }
    }

    fun saveTerminalHistory(history: List<String>) {
        _uiState.update { it.copy(terminalHistory = history) }
        viewModelScope.launch { storage.saveTerminalHistory(history) }
    }

    fun addDesktopNotification(title: String, message: String, source: String = "NEXUS") {
        if (!_uiState.value.settings.enableDesktopNotifications) return
        val n = DesktopNotification(
            id = "n_${UUID.randomUUID().toString().take(8)}",
            title = title,
            message = message,
            source = source,
            timestampMillis = System.currentTimeMillis()
        )
        _uiState.update { it.copy(notifications = (listOf(n) + it.notifications).take(30)) }
    }

    fun dismissNotification(id: String) {
        _uiState.update { it.copy(notifications = it.notifications.filterNot { n -> n.id == id }) }
    }

    fun clearNotifications() {
        _uiState.update { it.copy(notifications = emptyList()) }
    }

    // --- Shortcuts & Dock & Icons ---
    fun toggleFavorite(appKey: String) {
        val cur = _uiState.value.favoriteIds
        val updated = if (appKey in cur) cur - appKey else cur + appKey
        _uiState.update { it.copy(favoriteIds = updated) }
        persistAppPrefs()
    }

    fun toggleDockPin(appKey: String) {
        val cur = _uiState.value.dockPins
        val updated = if (appKey in cur) cur - appKey else (cur + appKey).take(7)
        _uiState.update { it.copy(dockPins = updated) }
        viewModelScope.launch { storage.saveDockPins(updated) }
    }

    fun addShortcutToWorkspace(
        label: String,
        builtinAppId: BuiltinAppId? = null,
        androidPackageName: String? = null
    ) {
        val ws = _uiState.value.settings.activeWorkspace
        val cur = _uiState.value.shortcuts
        val nextOrder = (cur.filter { it.workspaceIndex == ws }.maxOfOrNull { it.order } ?: -1) + 1
        val sc = DesktopShortcut(
            id = "sc_${UUID.randomUUID().toString().take(8)}",
            label = label,
            builtinAppId = builtinAppId,
            androidPackageName = androidPackageName,
            workspaceIndex = ws,
            order = nextOrder,
            customIconUri = _uiState.value.customIconMap[builtinAppId?.id ?: androidPackageName.orEmpty()]
        )
        val updated = cur + sc
        _uiState.update { it.copy(shortcuts = updated) }
        viewModelScope.launch { storage.saveShortcuts(updated) }
        showToast("Pinned $label to Workspace ${ws + 1}")
    }

    fun removeShortcut(id: String) {
        val updated = _uiState.value.shortcuts.filterNot { it.id == id }
        _uiState.update { it.copy(shortcuts = updated) }
        viewModelScope.launch { storage.saveShortcuts(updated) }
    }

    fun renameShortcut(id: String, newLabel: String) {
        val clean = newLabel.trim()
        if (clean.isEmpty()) return
        val updated = _uiState.value.shortcuts.map { if (it.id == id) it.copy(label = clean) else it }
        _uiState.update { it.copy(shortcuts = updated) }
        viewModelScope.launch { storage.saveShortcuts(updated) }
    }

    fun moveShortcutOrder(id: String, delta: Int) {
        val ws = _uiState.value.settings.activeWorkspace
        val inWs = _uiState.value.shortcuts.filter { it.workspaceIndex == ws }.sortedBy { it.order }.toMutableList()
        val idx = inWs.indexOfFirst { it.id == id }
        val targetIdx = (idx + delta).coerceIn(0, (inWs.size - 1).coerceAtLeast(0))
        if (idx >= 0 && targetIdx != idx) {
            val item = inWs.removeAt(idx)
            inWs.add(targetIdx, item)
            val reindexed = inWs.mapIndexed { i, s -> s.copy(order = i) }
            val others = _uiState.value.shortcuts.filterNot { it.workspaceIndex == ws }
            val updated = others + reindexed
            _uiState.update { it.copy(shortcuts = updated) }
            viewModelScope.launch { storage.saveShortcuts(updated) }
        }
    }

    suspend fun importWallpaperUri(uri: Uri) {
        storage.importImageToInternalStorage(uri, isWallpaper = true).onSuccess { savedPath ->
            updateTheme(_uiState.value.themeConfig.copy(wallpaperId = savedPath))
        }.onFailure { showToast("Wallpaper import failed: ${it.message}") }
    }

    suspend fun importCustomIconUri(appKey: String, uri: Uri) {
        storage.importImageToInternalStorage(uri, isWallpaper = false).onSuccess { savedPath ->
            val updatedMap = _uiState.value.customIconMap + (appKey to savedPath)
            val updatedShortcuts = _uiState.value.shortcuts.map { s ->
                if ((s.builtinAppId?.id == appKey) || (s.androidPackageName == appKey)) {
                    s.copy(customIconUri = savedPath)
                } else s
            }
            _uiState.update { it.copy(customIconMap = updatedMap, shortcuts = updatedShortcuts) }
            persistAppPrefs()
            storage.saveShortcuts(updatedShortcuts)
        }.onFailure { showToast("Icon import failed: ${it.message}") }
    }

    fun clearCustomIcon(appKey: String) {
        val updatedMap = _uiState.value.customIconMap - appKey
        val updatedShortcuts = _uiState.value.shortcuts.map { s ->
            if ((s.builtinAppId?.id == appKey) || (s.androidPackageName == appKey)) {
                s.copy(customIconUri = null)
            } else s
        }
        _uiState.update { it.copy(customIconMap = updatedMap, shortcuts = updatedShortcuts) }
        persistAppPrefs()
        viewModelScope.launch { storage.saveShortcuts(updatedShortcuts) }
    }

    // --- Widgets ---
    fun addWidget(type: WidgetType) {
        val st = _uiState.value
        val ws = st.settings.activeWorkspace
        val countInWs = st.widgets.count { it.workspaceIndex == ws }
        val w = DesktopWidget(
            id = "w_${type.name.lowercase()}_${UUID.randomUUID().toString().take(6)}",
            type = type,
            workspaceIndex = ws,
            xDp = 14f,
            yDp = (14f + (countInWs % 3) * 124f).coerceAtMost((st.desktopHeightDp - 140f).coerceAtLeast(14f)),
            widthDp = (st.desktopWidthDp - 28f).coerceIn(160f, 340f),
            heightDp = if (type.defaultHeightRows > 1) 142f else 108f
        )
        val updated = st.widgets + w
        _uiState.update { it.copy(widgets = updated, contextMenuOpen = false) }
        viewModelScope.launch { storage.saveWidgets(updated) }
    }

    fun moveWidget(id: String, dxDp: Float, dyDp: Float) {
        val st = _uiState.value
        val updated = st.widgets.map { w ->
            if (w.id != id) w
            else w.copy(
                xDp = (w.xDp + dxDp).coerceIn(0f, (st.desktopWidthDp - w.widthDp).coerceAtLeast(0f)),
                yDp = (w.yDp + dyDp).coerceIn(0f, (st.desktopHeightDp - w.heightDp).coerceAtLeast(0f))
            )
        }
        _uiState.update { it.copy(widgets = updated) }
        viewModelScope.launch { storage.saveWidgets(updated) }
    }

    fun resizeWidget(id: String, dwDp: Float, dhDp: Float) {
        val st = _uiState.value
        val updated = st.widgets.map { w ->
            if (w.id != id) w
            else w.copy(
                widthDp = (w.widthDp + dwDp).coerceIn(140f, (st.desktopWidthDp - w.xDp).coerceAtLeast(140f)),
                heightDp = (w.heightDp + dhDp).coerceIn(84f, (st.desktopHeightDp - w.yDp).coerceAtLeast(84f))
            )
        }
        _uiState.update { it.copy(widgets = updated) }
        viewModelScope.launch { storage.saveWidgets(updated) }
    }

    fun updateWidget(widget: DesktopWidget) {
        val updated = _uiState.value.widgets.map { if (it.id == widget.id) widget else it }
        _uiState.update { it.copy(widgets = updated) }
        viewModelScope.launch { storage.saveWidgets(updated) }
    }

    fun removeWidget(id: String) {
        val updated = _uiState.value.widgets.filterNot { it.id == id }
        _uiState.update { it.copy(widgets = updated) }
        viewModelScope.launch { storage.saveWidgets(updated) }
    }

    // --- Backup & Restore ---
    suspend fun exportBackupJson(): String = storage.exportBackupJson()

    suspend fun importBackupJson(rawJson: String): Result<Unit> {
        val res = storage.importBackupJson(rawJson)
        if (res.isSuccess) {
            val theme = storage.loadActiveTheme()
            val customThemes = storage.loadCustomThemes()
            val settings = storage.loadSettings()
            val shortcuts = storage.loadShortcuts()
            val dockPins = storage.loadDockPins()
            val widgets = storage.loadWidgets()
            val notes = storage.loadNotes()
            val events = storage.loadCalendarEvents()
            _uiState.update {
                it.copy(
                    themeConfig = theme,
                    customThemes = customThemes,
                    settings = settings,
                    shortcuts = shortcuts,
                    dockPins = dockPins,
                    widgets = widgets,
                    notes = notes,
                    calendarEvents = events
                )
            }
        }
        return res
    }

    suspend fun resetAllToDefaults() {
        storage.resetAllToDefaults()
        _uiState.update {
            it.copy(
                themeConfig = ThemePresets.NexusMidnight,
                settings = DesktopSettings(),
                shortcuts = storage.loadShortcuts(),
                widgets = storage.loadWidgets(),
                notes = storage.loadNotes(),
                windows = emptyList(),
                focusedWindowId = null
            )
        }
    }

    private fun persistAppPrefs() {
        val st = _uiState.value
        viewModelScope.launch {
            storage.saveAppPreferences(st.favoriteIds, st.recentIds, st.customIconMap)
        }
    }

    fun showToast(msg: String) {
        _uiState.update { it.copy(toastMessage = msg) }
        viewModelScope.launch {
            delay(2200)
            _uiState.update { if (it.toastMessage == msg) it.copy(toastMessage = null) else it }
        }
    }
}
