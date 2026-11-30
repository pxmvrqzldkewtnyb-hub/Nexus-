package com.nexus.desktop.settings

import android.content.Intent
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexus.desktop.applications.AppCatalog
import com.nexus.desktop.codestudio.EditorThemes
import com.nexus.desktop.common.AnimationPreset
import com.nexus.desktop.common.BuiltinAppId
import com.nexus.desktop.common.ConfirmActionDialog
import com.nexus.desktop.common.DesktopSettings
import com.nexus.desktop.common.DesktopThemeConfig
import com.nexus.desktop.common.DesktopWidget
import com.nexus.desktop.common.DockPosition
import com.nexus.desktop.common.WidgetType
import com.nexus.desktop.common.formatBytesHuman
import com.nexus.desktop.customization.ThemePresets
import com.nexus.desktop.notifications.SystemNotificationBridge
import com.nexus.desktop.terminal.TerminalColorThemes
import kotlinx.coroutines.launch
import java.util.UUID

enum class SettingsCategory(val title: String) {
    APPEARANCE("Appearance"),
    DESKTOP("Desktop"),
    WALLPAPER("Wallpaper"),
    DOCK("Dock"),
    WINDOWS("Windows"),
    ICONS("Icons"),
    WIDGETS("Widgets"),
    ANIMATIONS("Animations"),
    TERMINAL("Terminal"),
    CODE_STUDIO("Code Studio"),
    FILE_MANAGER("File Manager"),
    PERFORMANCE("Performance"),
    NOTIFICATIONS("Notifications"),
    STORAGE("Storage"),
    BACKUP("Backup"),
    ABOUT("About")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsApp(
    themeConfig: DesktopThemeConfig,
    customThemes: List<DesktopThemeConfig>,
    settings: DesktopSettings,
    widgets: List<DesktopWidget>,
    customIconMap: Map<String, String>,
    storageUsageBytes: Long,
    onUpdateTheme: (DesktopThemeConfig) -> Unit,
    onSaveCustomTheme: (String) -> Unit,
    onDeleteCustomTheme: (String) -> Unit,
    onUpdateSettings: (DesktopSettings) -> Unit,
    onAddWidget: (WidgetType) -> Unit,
    onRemoveWidget: (String) -> Unit,
    onImportWallpaperUri: suspend (android.net.Uri) -> Unit,
    onImportCustomIconUri: suspend (String, android.net.Uri) -> Unit,
    onClearCustomIcon: (String) -> Unit,
    onExportBackupJson: suspend () -> String,
    onImportBackupJson: suspend (String) -> Result<Unit>,
    onResetDefaults: suspend () -> Unit,
    onShowToast: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var selectedCategory by remember { mutableStateOf(SettingsCategory.APPEARANCE) }
    var newThemeName by remember { mutableStateOf("") }
    var showSaveThemeDialog by remember { mutableStateOf(false) }
    var showResetConfirm by remember { mutableStateOf(false) }
    var iconTargetAppKey by remember { mutableStateOf<String?>(null) }

    val wallpaperPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                onImportWallpaperUri(uri)
                onShowToast("Wallpaper updated")
            }
        }
    }

    val iconPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val target = iconTargetAppKey
        if (uri != null && target != null) {
            scope.launch {
                onImportCustomIconUri(target, uri)
                onShowToast("Custom icon applied")
            }
        }
    }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val json = onExportBackupJson()
                    context.contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray()) }
                    onShowToast("NEXUS Backup exported")
                }.onFailure { onShowToast("Export failed: ${it.message}") }
            }
        }
    }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val raw = context.contentResolver.openInputStream(uri)?.bufferedReader()?.readText().orEmpty()
                    onImportBackupJson(raw).getOrThrow()
                    onShowToast("Backup restored successfully")
                }.onFailure { onShowToast("Import failed: ${it.message}") }
            }
        }
    }

    Row(modifier = Modifier.fillMaxSize()) {
        // Left Category Rail
        LazyColumn(
            modifier = Modifier
                .width(116.dp)
                .fillMaxHeight()
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                .padding(6.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            items(SettingsCategory.entries) { cat ->
                val active = cat == selectedCategory
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (active) MaterialTheme.colorScheme.primary.copy(alpha = 0.25f) else Color.Transparent)
                        .clickable { selectedCategory = cat }
                        .padding(horizontal = 8.dp, vertical = 9.dp)
                        .testTag("settings_cat_${cat.name.lowercase()}")
                ) {
                    Text(
                        text = cat.title,
                        fontSize = 11.sp,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Normal,
                        color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Right Content Pane
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .verticalScroll(rememberScrollState())
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = selectedCategory.title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )

            when (selectedCategory) {
                SettingsCategory.APPEARANCE -> {
                    Text("Built-in & Saved Themes", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        (ThemePresets.BuiltInThemes + customThemes).forEach { t ->
                            FilterChip(
                                selected = t.id == themeConfig.id,
                                onClick = { onUpdateTheme(t) },
                                label = { Text(t.name, fontSize = 11.sp) }
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { showSaveThemeDialog = true }) {
                            Text("Save Current Theme", fontSize = 12.sp)
                        }
                        if (customThemes.any { it.id == themeConfig.id }) {
                            OutlinedButton(onClick = { onDeleteCustomTheme(themeConfig.id) }) {
                                Text("Delete", fontSize = 12.sp)
                            }
                        }
                    }

                    Text("Accent Color", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        ThemePresets.AccentSwatches.forEach { (name, hex) ->
                            val selected = themeConfig.accentColorHex == hex
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(Color(hex))
                                    .border(if (selected) 3.dp else 1.dp, Color.White, CircleShape)
                                    .clickable { onUpdateTheme(themeConfig.copy(accentColorHex = hex)) }
                            )
                        }
                    }

                    Text("Desktop Font", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Space Grotesk", "Inter", "JetBrains Mono", "System").forEach { font ->
                            FilterChip(
                                selected = themeConfig.fontPreset == font,
                                onClick = { onUpdateTheme(themeConfig.copy(fontPreset = font)) },
                                label = { Text(font, fontSize = 11.sp) }
                            )
                        }
                    }
                }

                SettingsCategory.DESKTOP -> {
                    Text("Workspaces: ${settings.workspaceCount}")
                    Slider(
                        value = settings.workspaceCount.toFloat(),
                        onValueChange = { onUpdateSettings(settings.copy(workspaceCount = it.toInt().coerceIn(1, 6))) },
                        valueRange = 1f..6f,
                        steps = 4
                    )
                    Text("Grid Columns: ${themeConfig.gridColumns}")
                    Slider(
                        value = themeConfig.gridColumns.toFloat(),
                        onValueChange = { onUpdateTheme(themeConfig.copy(gridColumns = it.toInt().coerceIn(3, 6))) },
                        valueRange = 3f..6f,
                        steps = 2
                    )
                    SettingSwitchRow(
                        label = "Lock Desktop Layout",
                        checked = settings.lockDesktopLayout,
                        onCheckedChange = { onUpdateSettings(settings.copy(lockDesktopLayout = it)) }
                    )
                    SettingSwitchRow(
                        label = "Show Seconds in Status Bar",
                        checked = settings.showSecondsInStatusBar,
                        onCheckedChange = { onUpdateSettings(settings.copy(showSecondsInStatusBar = it)) }
                    )
                    SettingSwitchRow(
                        label = "Show RAM Badge in Status Bar",
                        checked = settings.showStatusBarRam,
                        onCheckedChange = { onUpdateSettings(settings.copy(showStatusBarRam = it)) }
                    )
                }

                SettingsCategory.WALLPAPER -> {
                    ThemePresets.BuiltInWallpapers.forEach { (id, name) ->
                        FilterChip(
                            selected = themeConfig.wallpaperId == id,
                            onClick = { onUpdateTheme(themeConfig.copy(wallpaperId = id)) },
                            label = { Text(name) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Button(onClick = {
                        wallpaperPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }) {
                        Icon(Icons.Rounded.Image, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Import Custom Wallpaper")
                    }
                }

                SettingsCategory.DOCK -> {
                    Text("Dock Position", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        DockPosition.entries.forEach { pos ->
                            FilterChip(
                                selected = themeConfig.dockPosition == pos,
                                onClick = { onUpdateTheme(themeConfig.copy(dockPosition = pos)) },
                                label = { Text(pos.label) }
                            )
                        }
                    }
                    Text("Dock Transparency: ${(themeConfig.dockAlpha * 100).toInt()}%")
                    Slider(
                        value = themeConfig.dockAlpha,
                        onValueChange = { onUpdateTheme(themeConfig.copy(dockAlpha = it)) },
                        valueRange = 0.4f..1f
                    )
                }

                SettingsCategory.WINDOWS -> {
                    Text("Window Opacity: ${(themeConfig.windowAlpha * 100).toInt()}%")
                    Slider(
                        value = themeConfig.windowAlpha,
                        onValueChange = { onUpdateTheme(themeConfig.copy(windowAlpha = it)) },
                        valueRange = 0.65f..1f
                    )
                    Text("Border Thickness: ${String.format("%.1f", themeConfig.windowBorderWidthDp)} dp")
                    Slider(
                        value = themeConfig.windowBorderWidthDp,
                        onValueChange = { onUpdateTheme(themeConfig.copy(windowBorderWidthDp = it)) },
                        valueRange = 0f..3f
                    )
                    Text("Corner Radius: ${themeConfig.windowCornerRadiusDp.toInt()} dp")
                    Slider(
                        value = themeConfig.windowCornerRadiusDp,
                        onValueChange = { onUpdateTheme(themeConfig.copy(windowCornerRadiusDp = it)) },
                        valueRange = 0f..22f
                    )
                    SettingSwitchRow(
                        label = "Remember Window Positions",
                        checked = settings.rememberWindowPositions,
                        onCheckedChange = { onUpdateSettings(settings.copy(rememberWindowPositions = it)) }
                    )
                }

                SettingsCategory.ICONS -> {
                    Text("Icon Size: ${themeConfig.iconSizeDp} dp")
                    Slider(
                        value = themeConfig.iconSizeDp.toFloat(),
                        onValueChange = { onUpdateTheme(themeConfig.copy(iconSizeDp = it.toInt())) },
                        valueRange = 36f..68f
                    )
                    SettingSwitchRow(
                        label = "Show Icon Labels",
                        checked = themeConfig.showIconLabels,
                        onCheckedChange = { onUpdateTheme(themeConfig.copy(showIconLabels = it)) }
                    )
                    Text("Customize Built-in App Icons (PNG/JPG)", style = MaterialTheme.typography.labelMedium)
                    BuiltinAppId.entries.forEach { app ->
                        val hasCustom = customIconMap.containsKey(app.id)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(app.defaultTitle, modifier = Modifier.weight(1f), fontSize = 13.sp)
                            OutlinedButton(onClick = {
                                iconTargetAppKey = app.id
                                iconPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            }) {
                                Text(if (hasCustom) "Change" else "Import", fontSize = 11.sp)
                            }
                            if (hasCustom) {
                                IconButton(onClick = { onClearCustomIcon(app.id) }) {
                                    Icon(Icons.Rounded.Delete, contentDescription = "Reset icon", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }

                SettingsCategory.WIDGETS -> {
                    Text("Add Widget to Current Workspace", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        WidgetType.entries.forEach { type ->
                            OutlinedButton(onClick = { onAddWidget(type); onShowToast("Added ${type.title} widget") }) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(type.title, fontSize = 11.sp)
                            }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text("Active Widgets (${widgets.size})", style = MaterialTheme.typography.labelMedium)
                    widgets.forEach { w ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("${w.type.title} (WS ${w.workspaceIndex + 1})", modifier = Modifier.weight(1f), fontSize = 12.sp)
                            IconButton(onClick = { onRemoveWidget(w.id) }) {
                                Icon(Icons.Rounded.Delete, contentDescription = "Remove widget", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }

                SettingsCategory.ANIMATIONS -> {
                    Text("Animation Preset", style = MaterialTheme.typography.labelMedium)
                    AnimationPreset.entries.forEach { preset ->
                        FilterChip(
                            selected = settings.animationPreset == preset,
                            onClick = { onUpdateSettings(settings.copy(animationPreset = preset)) },
                            label = { Text("${preset.label} Animation Mode") },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Text(
                        "Tip: Use REDUCED or OFF on 3 GB RAM / low-end ARM32 devices for maximum responsiveness.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                SettingsCategory.TERMINAL -> {
                    val ts = settings.terminalSettings
                    Text("Terminal Font Size: ${ts.fontSizeSp} sp")
                    Slider(
                        value = ts.fontSizeSp.toFloat(),
                        onValueChange = {
                            onUpdateSettings(settings.copy(terminalSettings = ts.copy(fontSizeSp = it.toInt())))
                        },
                        valueRange = 10f..20f
                    )
                    Text("Terminal Color Theme", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        TerminalColorThemes.forEach { tt ->
                            FilterChip(
                                selected = ts.themeName == tt.name,
                                onClick = { onUpdateSettings(settings.copy(terminalSettings = ts.copy(themeName = tt.name))) },
                                label = { Text(tt.name, fontSize = 11.sp) }
                            )
                        }
                    }
                }

                SettingsCategory.CODE_STUDIO -> {
                    val cs = settings.codeStudioSettings
                    Text("Editor Font Size: ${cs.fontSizeSp} sp")
                    Slider(
                        value = cs.fontSizeSp.toFloat(),
                        onValueChange = { onUpdateSettings(settings.copy(codeStudioSettings = cs.copy(fontSizeSp = it.toInt()))) },
                        valueRange = 10f..20f
                    )
                    Text("Editor Theme", style = MaterialTheme.typography.labelMedium)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        EditorThemes.forEach { et ->
                            FilterChip(
                                selected = cs.themeName == et.name,
                                onClick = { onUpdateSettings(settings.copy(codeStudioSettings = cs.copy(themeName = et.name))) },
                                label = { Text(et.name, fontSize = 11.sp) }
                            )
                        }
                    }
                    SettingSwitchRow(
                        label = "Show Line Numbers",
                        checked = cs.showLineNumbers,
                        onCheckedChange = { onUpdateSettings(settings.copy(codeStudioSettings = cs.copy(showLineNumbers = it))) }
                    )
                    SettingSwitchRow(
                        label = "Auto-Indent",
                        checked = cs.autoIndent,
                        onCheckedChange = { onUpdateSettings(settings.copy(codeStudioSettings = cs.copy(autoIndent = it))) }
                    )
                }

                SettingsCategory.FILE_MANAGER -> {
                    SettingSwitchRow(
                        label = "Show Hidden Files (.*)",
                        checked = settings.showHiddenFiles,
                        onCheckedChange = { onUpdateSettings(settings.copy(showHiddenFiles = it)) }
                    )
                    SettingSwitchRow(
                        label = "Confirm Destructive Actions",
                        checked = settings.confirmDestructiveActions,
                        onCheckedChange = { onUpdateSettings(settings.copy(confirmDestructiveActions = it)) }
                    )
                }

                SettingsCategory.PERFORMANCE -> {
                    SettingSwitchRow(
                        label = "Low-RAM Optimization Mode (3 GB Target)",
                        checked = settings.lowRamPerformanceMode,
                        onCheckedChange = { enabled ->
                            onUpdateSettings(
                                settings.copy(
                                    lowRamPerformanceMode = enabled,
                                    animationPreset = if (enabled) AnimationPreset.REDUCED else settings.animationPreset
                                )
                            )
                        }
                    )
                    Text(
                        "When enabled, animations switch to Reduced, wallpaper crossfades are simplified, and memory caches stay compact.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                SettingsCategory.NOTIFICATIONS -> {
                    SettingSwitchRow(
                        label = "Enable NEXUS Desktop Notifications",
                        checked = settings.enableDesktopNotifications,
                        onCheckedChange = { onUpdateSettings(settings.copy(enableDesktopNotifications = it)) }
                    )
                    val listenerEnabled = SystemNotificationBridge.isListenerEnabled(context)
                    Text("Android Notification Mirroring: ${if (listenerEnabled) "Granted" else "Not Enabled"}")
                    OutlinedButton(onClick = { SystemNotificationBridge.openListenerPermissionSettings(context) }) {
                        Text("Configure Notification Access")
                    }
                }

                SettingsCategory.STORAGE -> {
                    Text("NEXUS Local Workspace Usage: ${formatBytesHuman(storageUsageBytes)}", fontWeight = FontWeight.SemiBold)
                    Text(
                        "Includes notes, Code Studio projects, custom downscaled icons, wallpapers, themes, and desktop layout.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                SettingsCategory.BACKUP -> {
                    Button(onClick = { exportBackupLauncher.launch("nexus_backup_${System.currentTimeMillis()}.json") }) {
                        Icon(Icons.Rounded.Download, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Export Backup (.json)")
                    }
                    OutlinedButton(onClick = { importBackupLauncher.launch(arrayOf("application/json", "*/*")) }) {
                        Icon(Icons.Rounded.UploadFile, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Import & Restore Backup")
                    }
                    OutlinedButton(onClick = { showResetConfirm = true }) {
                        Icon(Icons.Rounded.Restore, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                        Spacer(Modifier.width(8.dp))
                        Text("Reset All Settings", color = MaterialTheme.colorScheme.error)
                    }
                }

                SettingsCategory.ABOUT -> {
                    val isDefault = AppCatalog.isDefaultLauncher(context)
                    Text("NEXUS Linux Desktop v1.0", fontWeight = FontWeight.Bold)
                    Text("Android ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})")
                    Text("Device: ${Build.MANUFACTURER} ${Build.MODEL}")
                    Text("Default HOME Launcher: ${if (isDefault) "Active (NEXUS)" else "Not Set"}")
                    Button(onClick = { AppCatalog.openDefaultLauncherSettings(context) }) {
                        Icon(Icons.Rounded.Home, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Set Default Launcher")
                    }
                }
            }
        }
    }

    if (showSaveThemeDialog) {
        AlertDialog(
            onDismissRequest = { showSaveThemeDialog = false },
            title = { Text("Save Custom Theme") },
            text = {
                OutlinedTextField(value = newThemeName, onValueChange = { newThemeName = it }, label = { Text("Theme name") }, singleLine = true)
            },
            confirmButton = {
                Button(onClick = {
                    val name = newThemeName.trim().ifBlank { "Custom ${customThemes.size + 1}" }
                    onSaveCustomTheme(name)
                    newThemeName = ""
                    showSaveThemeDialog = false
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showSaveThemeDialog = false }) { Text("Cancel") } }
        )
    }

    if (showResetConfirm) {
        ConfirmActionDialog(
            title = "Reset NEXUS Desktop?",
            message = "Restore default themes, shortcuts, widgets, and settings?",
            confirmLabel = "Reset",
            onConfirm = {
                scope.launch {
                    onResetDefaults()
                    showResetConfirm = false
                    onShowToast("Restored defaults")
                }
            },
            onDismiss = { showResetConfirm = false }
        )
    }
}

@Composable
private fun SettingSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
