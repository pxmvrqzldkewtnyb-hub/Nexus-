package com.nexus.desktop.launcher

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.theme.NexusDesktopTheme
import com.nexus.desktop.animations.AnimationEngine
import com.nexus.desktop.applications.CalculatorApp
import com.nexus.desktop.applications.CalendarApp
import com.nexus.desktop.applications.ImageViewerApp
import com.nexus.desktop.applications.MusicPlayerApp
import com.nexus.desktop.clock.ClockApp
import com.nexus.desktop.codestudio.CodeStudioApp
import com.nexus.desktop.common.AnimationPreset
import com.nexus.desktop.common.BuiltinAppId
import com.nexus.desktop.common.DockPosition
import com.nexus.desktop.common.WindowSnapZone
import com.nexus.desktop.desktop.DesktopContextMenuCard
import com.nexus.desktop.desktop.DesktopShortcutIcon
import com.nexus.desktop.desktop.DesktopStatusBar
import com.nexus.desktop.desktop.DesktopViewModel
import com.nexus.desktop.desktop.NexusWallpaperLayer
import com.nexus.desktop.desktop.StartMenuDrawer
import com.nexus.desktop.desktop.TaskbarDock
import com.nexus.desktop.filemanager.FileManagerApp
import com.nexus.desktop.monitor.SystemMonitorApp
import com.nexus.desktop.notes.NotesApp
import com.nexus.desktop.notifications.NotificationCenterDrawer
import com.nexus.desktop.settings.SettingsApp
import com.nexus.desktop.terminal.TerminalApp
import com.nexus.desktop.widgets.DesktopWidgetView
import com.nexus.desktop.windowmanager.FloatingWindowFrame
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NexusLauncherRoot(
    viewModel: DesktopViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val theme = state.themeConfig
    val settings = state.settings
    val animPreset = settings.animationPreset

    NexusDesktopTheme(
        accentColor = Color(theme.accentColorHex),
        surfaceColor = Color(theme.surfaceColorHex),
        backgroundColor = Color(theme.backgroundColorHex),
        fontPreset = theme.fontPreset
    ) {
        // Real HOME Launcher Back Navigation
        BackHandler(enabled = true) {
            when {
                state.contextMenuOpen -> viewModel.toggleContextMenu(false)
                state.startMenuOpen -> viewModel.toggleStartMenu(false)
                state.notificationCenterOpen -> viewModel.toggleNotificationCenter(false)
                state.widgetEditMode -> viewModel.toggleWidgetEditMode(false)
                state.focusedWindowId != null -> viewModel.minimizeWindow(state.focusedWindowId!!)
                settings.activeWorkspace != 0 -> viewModel.switchWorkspace(0)
            }
        }

        val timePattern = if (settings.showSecondsInStatusBar) "HH:mm:ss" else "HH:mm"
        val timeText = SimpleDateFormat(timePattern, Locale.getDefault()).format(Date(state.nowMillis))
        val dateText = SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(Date(state.nowMillis))
        val metrics = state.metrics

        Box(modifier = Modifier.fillMaxSize()) {
            // Full-bleed wallpaper behind status/navigation bars
            NexusWallpaperLayer(
                wallpaperId = theme.wallpaperId,
                backgroundColor = Color(theme.backgroundColorHex),
                accentColor = Color(theme.accentColorHex)
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .windowInsetsPadding(WindowInsets.navigationBars)
            ) {
                // Top Status Bar
                DesktopStatusBar(
                    timeText = timeText,
                    dateText = dateText,
                    batteryPercent = metrics?.batteryPercent ?: -1,
                    isCharging = metrics?.isCharging ?: false,
                    ramPercent = metrics?.let { (it.ramUsagePercent * 100).toInt() },
                    showRam = settings.showStatusBarRam,
                    workspaceCount = settings.workspaceCount,
                    activeWorkspace = settings.activeWorkspace,
                    notificationCount = state.notifications.size,
                    onToggleStartMenu = { viewModel.toggleStartMenu() },
                    onSelectWorkspace = { viewModel.switchWorkspace(it) },
                    onToggleNotificationCenter = { viewModel.toggleNotificationCenter() }
                )

                // Main Desktop Canvas + Dock Arrangement (Bottom, Left, or Right)
                val dockComposable: @Composable () -> Unit = {
                    TaskbarDock(
                        dockPins = state.dockPins,
                        runningWindows = state.windows,
                        focusedWindowId = state.focusedWindowId,
                        themeConfig = theme,
                        customIconMap = state.customIconMap,
                        onToggleStartMenu = { viewModel.toggleStartMenu() },
                        onOpenBuiltin = { viewModel.openBuiltinApp(it) },
                        onOpenAndroid = { viewModel.openAndroidApp(it) },
                        onFocusOrToggleWindow = { win ->
                            if (win.isMinimized || win.windowId != state.focusedWindowId) {
                                viewModel.focusWindow(win.windowId)
                            } else {
                                viewModel.minimizeWindow(win.windowId)
                            }
                        },
                        modifier = Modifier.padding(6.dp)
                    )
                }

                val desktopArea: @Composable (Modifier) -> Unit = { areaModifier ->
                    BoxWithConstraints(
                        modifier = areaModifier
                            .pointerInput(settings.activeWorkspace, settings.workspaceCount) {
                                detectTapGestures(
                                    onTap = {
                                        if (state.startMenuOpen) viewModel.toggleStartMenu(false)
                                        if (state.notificationCenterOpen) viewModel.toggleNotificationCenter(false)
                                        if (state.contextMenuOpen) viewModel.toggleContextMenu(false)
                                    },
                                    onLongPress = { viewModel.toggleContextMenu(true) }
                                )
                            }
                            .pointerInput(settings.activeWorkspace, settings.workspaceCount) {
                                var dragAccum = 0f
                                detectHorizontalDragGestures(
                                    onDragStart = { dragAccum = 0f },
                                    onDragEnd = {
                                        if (dragAccum > 140f && settings.activeWorkspace > 0) {
                                            viewModel.switchWorkspace(settings.activeWorkspace - 1)
                                        } else if (dragAccum < -140f && settings.activeWorkspace < settings.workspaceCount - 1) {
                                            viewModel.switchWorkspace(settings.activeWorkspace + 1)
                                        }
                                    }
                                ) { _, dragAmount ->
                                    dragAccum += dragAmount
                                }
                            }
                            .testTag("desktop_canvas")
                    ) {
                        val widthDp = maxWidth.value
                        val heightDp = maxHeight.value
                        viewModel.updateDesktopBounds(widthDp, heightDp)

                        // Desktop Shortcuts Grid (bottom-aligned or spaced cleanly below widgets)
                        val workspaceShortcuts = state.shortcuts
                            .filter { it.workspaceIndex == settings.activeWorkspace }
                            .sortedBy { it.order }

                        // Widgets Layer
                        val workspaceWidgets = state.widgets.filter { it.workspaceIndex == settings.activeWorkspace }
                        if (metrics != null) {
                            workspaceWidgets.forEach { widget ->
                                DesktopWidgetView(
                                    widget = widget,
                                    nowMillis = state.nowMillis,
                                    metrics = metrics,
                                    notes = state.notes,
                                    events = state.calendarEvents,
                                    isEditMode = state.widgetEditMode,
                                    desktopWidthDp = widthDp,
                                    desktopHeightDp = heightDp,
                                    onMoveWidget = { id, dx, dy -> viewModel.moveWidget(id, dx, dy) },
                                    onResizeWidget = { id, dw, dh -> viewModel.resizeWidget(id, dw, dh) },
                                    onRemoveWidget = { id -> viewModel.removeWidget(id) },
                                    onUpdateWidget = { w -> viewModel.updateWidget(w) },
                                    onOpenApp = { app -> viewModel.openBuiltinApp(app) }
                                )
                            }
                        }

                        // Shortcuts Layer (positioned cleanly in lower desktop region)
                        FlowRow(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 14.dp),
                            maxItemsInEachRow = theme.gridColumns,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            workspaceShortcuts.forEach { sc ->
                                DesktopShortcutIcon(
                                    shortcut = sc,
                                    themeConfig = theme,
                                    customIconMap = state.customIconMap,
                                    locked = settings.lockDesktopLayout,
                                    onOpen = {
                                        if (sc.builtinAppId != null) viewModel.openBuiltinApp(sc.builtinAppId)
                                        else if (sc.androidPackageName != null) viewModel.openAndroidApp(sc.androidPackageName)
                                    },
                                    onRename = { label -> viewModel.renameShortcut(sc.id, label) },
                                    onMoveOrder = { delta -> viewModel.moveShortcutOrder(sc.id, delta) },
                                    onRemove = { viewModel.removeShortcut(sc.id) }
                                )
                            }
                        }

                        // Window Snap Zone Preview Overlay
                        if (state.snapPreviewZone != WindowSnapZone.NONE) {
                            val snapMod = when (state.snapPreviewZone) {
                                WindowSnapZone.LEFT_HALF -> Modifier.fillMaxHeight().fillMaxWidth(0.5f).align(Alignment.CenterStart)
                                WindowSnapZone.RIGHT_HALF -> Modifier.fillMaxHeight().fillMaxWidth(0.5f).align(Alignment.CenterEnd)
                                WindowSnapZone.MAXIMIZE -> Modifier.fillMaxSize()
                                WindowSnapZone.NONE -> Modifier
                            }
                            Box(
                                modifier = snapMod
                                    .padding(6.dp)
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.22f), RoundedCornerShape(14.dp))
                                    .border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(14.dp))
                                    .zIndex(5f)
                            )
                        }

                        // Floating Windows Layer
                        state.windows.filterNot { it.isMinimized }.sortedBy { it.zIndex }.forEach { win ->
                            FloatingWindowFrame(
                                window = win,
                                isFocused = win.windowId == state.focusedWindowId,
                                themeConfig = theme,
                                animationPreset = animPreset,
                                onFocus = { viewModel.focusWindow(win.windowId) },
                                onMinimize = { viewModel.minimizeWindow(win.windowId) },
                                onToggleMaximize = { viewModel.toggleMaximizeWindow(win.windowId) },
                                onClose = { viewModel.closeWindow(win.windowId) },
                                onDragDelta = { dx, dy -> viewModel.moveWindow(win.windowId, dx, dy) },
                                onDragEnd = { viewModel.endWindowDrag(win.windowId) },
                                onResizeDelta = { dw, dh -> viewModel.resizeWindow(win.windowId, dw, dh) }
                            ) {
                                RenderBuiltinWindowContent(
                                    appId = win.appId,
                                    launchArg = win.launchArg,
                                    state = state,
                                    viewModel = viewModel
                                )
                            }
                        }

                        // Desktop Context Menu
                        androidx.compose.animation.AnimatedVisibility(
                            visible = state.contextMenuOpen,
                            enter = fadeIn(AnimationEngine.floatSpec(animPreset)),
                            exit = fadeOut(AnimationEngine.floatSpec(animPreset)),
                            modifier = Modifier
                                .align(Alignment.Center)
                                .zIndex(100f)
                        ) {
                            DesktopContextMenuCard(
                                widgetEditMode = state.widgetEditMode,
                                onOpenBuiltin = { viewModel.openBuiltinApp(it) },
                                onToggleWidgetEdit = { viewModel.toggleWidgetEditMode() },
                                onSwitchNextWorkspace = {
                                    viewModel.switchWorkspace((settings.activeWorkspace + 1) % settings.workspaceCount)
                                },
                                onClose = { viewModel.toggleContextMenu(false) }
                            )
                        }

                        // Start / Application Menu Overlay
                        androidx.compose.animation.AnimatedVisibility(
                            visible = state.startMenuOpen,
                            enter = slideInVertically(AnimationEngine.offsetSpec(animPreset)) { it / 2 } + fadeIn(AnimationEngine.floatSpec(animPreset)),
                            exit = slideOutVertically(AnimationEngine.offsetSpec(animPreset)) { it / 2 } + fadeOut(AnimationEngine.floatSpec(animPreset)),
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .zIndex(110f)
                        ) {
                            StartMenuDrawer(
                                installedApps = state.installedApps,
                                favoriteIds = state.favoriteIds,
                                recentIds = state.recentIds,
                                dockPins = state.dockPins,
                                customIconMap = state.customIconMap,
                                onLaunchBuiltin = { viewModel.openBuiltinApp(it) },
                                onLaunchAndroid = { viewModel.openAndroidApp(it) },
                                onToggleFavorite = { viewModel.toggleFavorite(it) },
                                onPinToDesktop = { label, b, pkg -> viewModel.addShortcutToWorkspace(label, b, pkg) },
                                onToggleDockPin = { viewModel.toggleDockPin(it) },
                                onClose = { viewModel.toggleStartMenu(false) }
                            )
                        }

                        // Notification Center Overlay
                        androidx.compose.animation.AnimatedVisibility(
                            visible = state.notificationCenterOpen,
                            enter = slideInVertically(AnimationEngine.offsetSpec(animPreset)) { -it / 2 } + fadeIn(AnimationEngine.floatSpec(animPreset)),
                            exit = slideOutVertically(AnimationEngine.offsetSpec(animPreset)) { -it / 2 } + fadeOut(AnimationEngine.floatSpec(animPreset)),
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .zIndex(120f)
                        ) {
                            NotificationCenterDrawer(
                                timeText = timeText,
                                dateText = dateText,
                                batteryPercent = metrics?.batteryPercent ?: -1,
                                isCharging = metrics?.isCharging ?: false,
                                notifications = state.notifications,
                                animationPreset = animPreset,
                                lockLayout = settings.lockDesktopLayout,
                                onToggleLockLayout = {
                                    viewModel.updateSettings(settings.copy(lockDesktopLayout = !settings.lockDesktopLayout))
                                },
                                onCycleAnimationPreset = { viewModel.cycleAnimationPreset() },
                                onOpenBuiltinApp = { viewModel.openBuiltinApp(it) },
                                onDismissNotification = { viewModel.dismissNotification(it) },
                                onClearAll = { viewModel.clearNotifications() },
                                onClose = { viewModel.toggleNotificationCenter(false) }
                            )
                        }

                        // Desktop Toast Banner
                        state.toastMessage?.let { toast ->
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.94f),
                                shape = RoundedCornerShape(12.dp),
                                shadowElevation = 8.dp,
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .padding(top = 10.dp)
                                    .zIndex(200f)
                            ) {
                                Text(
                                    text = toast,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                }

                when (theme.dockPosition) {
                    DockPosition.BOTTOM -> {
                        desktopArea(Modifier.weight(1f).fillMaxWidth())
                        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            dockComposable()
                        }
                    }
                    DockPosition.LEFT -> {
                        Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                            dockComposable()
                            desktopArea(Modifier.weight(1f).fillMaxHeight())
                        }
                    }
                    DockPosition.RIGHT -> {
                        Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                            desktopArea(Modifier.weight(1f).fillMaxHeight())
                            dockComposable()
                        }
                    }
                }
            }

            // Boot Splash Transition (respects AnimationPreset)
            AnimatedVisibility(
                visible = state.bootOverlayVisible || !state.isReady,
                enter = fadeIn(AnimationEngine.floatSpec(AnimationPreset.NORMAL)),
                exit = fadeOut(AnimationEngine.floatSpec(animPreset, 260))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFF050811)),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "NEXUS",
                            fontSize = 34.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Linux Desktop Environment",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(16.dp))
                        CircularProgressIndicator(modifier = Modifier.size(26.dp), strokeWidth = 2.5.dp)
                    }
                }
            }
        }
    }
}

@Composable
private fun RenderBuiltinWindowContent(
    appId: BuiltinAppId,
    launchArg: String?,
    state: com.nexus.desktop.desktop.NexusDesktopUiState,
    viewModel: DesktopViewModel
) {
    when (appId) {
        BuiltinAppId.TERMINAL -> TerminalApp(
            homeDir = viewModel.storage.homeDir,
            settings = state.settings,
            initialHistory = state.terminalHistory,
            installedAppLabels = state.installedApps.map { it.label },
            onPersistHistory = { viewModel.saveTerminalHistory(it) },
            onUpdateTerminalSettings = { font, themeName -> viewModel.updateTerminalSettings(font, themeName) },
            onLaunchBuiltinApp = { viewModel.openBuiltinApp(it) },
            onShowToast = { viewModel.showToast(it) }
        )
        BuiltinAppId.NOTES -> NotesApp(
            notes = state.notes,
            onSaveNotes = { viewModel.saveNotes(it) },
            onShowToast = { viewModel.showToast(it) }
        )
        BuiltinAppId.SYSTEM_MONITOR -> SystemMonitorApp()
        BuiltinAppId.CLOCK -> ClockApp(
            onNotify = { title, msg ->
                viewModel.addDesktopNotification(title, msg, "Clock")
                viewModel.showToast("$title: $msg")
            }
        )
        BuiltinAppId.FILE_MANAGER -> FileManagerApp(
            homeDir = viewModel.storage.homeDir,
            showHiddenFiles = state.settings.showHiddenFiles,
            confirmDestructive = state.settings.confirmDestructiveActions,
            onOpenInBuiltinApp = { targetApp, arg -> viewModel.openBuiltinApp(targetApp, arg) },
            onShowToast = { viewModel.showToast(it) }
        )
        BuiltinAppId.CODE_STUDIO -> CodeStudioApp(
            homeDir = viewModel.storage.homeDir,
            settings = state.settings.codeStudioSettings,
            initialFilePath = launchArg,
            onUpdateSettings = { viewModel.updateCodeStudioSettings(it) },
            onShowToast = { viewModel.showToast(it) }
        )
        BuiltinAppId.CALCULATOR -> CalculatorApp()
        BuiltinAppId.CALENDAR -> CalendarApp(
            events = state.calendarEvents,
            onSaveEvents = { viewModel.saveCalendarEvents(it) },
            onAddDesktopNotification = { t, m -> viewModel.addDesktopNotification(t, m, "Calendar") }
        )
        BuiltinAppId.MUSIC_PLAYER -> MusicPlayerApp(initialAudioUri = launchArg)
        BuiltinAppId.IMAGE_VIEWER -> ImageViewerApp(
            homeDir = viewModel.storage.homeDir,
            wallpapersDir = viewModel.storage.wallpapersDir,
            initialUri = launchArg,
            onSetWallpaperUri = { viewModel.updateTheme(state.themeConfig.copy(wallpaperId = it)) },
            onImportImageUri = { uri ->
                viewModel.storage.importImageToInternalStorage(uri, isWallpaper = true).getOrNull()
            },
            onShowToast = { viewModel.showToast(it) }
        )
        BuiltinAppId.SETTINGS -> SettingsApp(
            themeConfig = state.themeConfig,
            customThemes = state.customThemes,
            settings = state.settings,
            widgets = state.widgets,
            customIconMap = state.customIconMap,
            storageUsageBytes = viewModel.storage.calculateStorageUsageBytes(),
            onUpdateTheme = { viewModel.updateTheme(it) },
            onSaveCustomTheme = { viewModel.saveCustomTheme(it) },
            onDeleteCustomTheme = { viewModel.deleteCustomTheme(it) },
            onUpdateSettings = { viewModel.updateSettings(it) },
            onAddWidget = { viewModel.addWidget(it) },
            onRemoveWidget = { viewModel.removeWidget(it) },
            onImportWallpaperUri = { uri -> viewModel.importWallpaperUri(uri) },
            onImportCustomIconUri = { appKey, uri -> viewModel.importCustomIconUri(appKey, uri) },
            onClearCustomIcon = { viewModel.clearCustomIcon(it) },
            onExportBackupJson = { viewModel.exportBackupJson() },
            onImportBackupJson = { raw -> viewModel.importBackupJson(raw) },
            onResetDefaults = { viewModel.resetAllToDefaults() },
            onShowToast = { viewModel.showToast(it) }
        )
    }
}
