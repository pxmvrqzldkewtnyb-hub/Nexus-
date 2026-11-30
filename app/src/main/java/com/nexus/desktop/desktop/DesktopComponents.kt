package com.nexus.desktop.desktop

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.ui.theme.JetBrainsMonoFamily
import com.nexus.desktop.common.BuiltinAppId
import com.nexus.desktop.common.DesktopShortcut
import com.nexus.desktop.common.DesktopThemeConfig
import com.nexus.desktop.common.DesktopWindow
import com.nexus.desktop.common.DockPosition
import com.nexus.desktop.common.NexusAppIcon
import com.nexus.desktop.common.iconVector

@Composable
fun NexusWallpaperLayer(
    wallpaperId: String,
    backgroundColor: Color,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    when {
        wallpaperId == "builtin:nexus_wave" -> Image(
            painter = painterResource(R.drawable.img_wallpaper_nexus_wave),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = modifier.fillMaxSize()
        )
        wallpaperId == "builtin:obsidian_grid" -> Image(
            painter = painterResource(R.drawable.img_wallpaper_obsidian_grid),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = modifier.fillMaxSize()
        )
        wallpaperId == "builtin:cobalt_gradient" -> Box(
            modifier = modifier
                .fillMaxSize()
                .background(
                    Brush.linearGradient(
                        listOf(Color(0xFF020617), Color(0xFF0F172A), accentColor.copy(alpha = 0.25f))
                    )
                )
        )
        wallpaperId == "builtin:nord_aurora" -> Box(
            modifier = modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFF0F172A), Color(0xFF1E293B), Color(0xFF0C4A6E).copy(alpha = 0.55f))
                    )
                )
        )
        wallpaperId == "builtin:deep_black" -> Box(
            modifier = modifier.fillMaxSize().background(Color(0xFF020409))
        )
        wallpaperId.startsWith("file://") || wallpaperId.startsWith("content://") -> AsyncImage(
            model = ImageRequest.Builder(context)
                .data(wallpaperId)
                .size(1600)
                .build(),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = modifier.fillMaxSize()
        )
        else -> Box(
            modifier = modifier.fillMaxSize().background(backgroundColor)
        )
    }
}

@Composable
fun DesktopStatusBar(
    timeText: String,
    dateText: String,
    batteryPercent: Int,
    isCharging: Boolean,
    ramPercent: Int?,
    showRam: Boolean,
    workspaceCount: Int,
    activeWorkspace: Int,
    notificationCount: Int,
    onToggleStartMenu: () -> Unit,
    onSelectWorkspace: (Int) -> Unit,
    onToggleNotificationCenter: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(44.dp)
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.86f))
            .border(0.5.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // NEXUS Start Pill
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.2f))
                .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                .clickable(onClick = onToggleStartMenu)
                .padding(horizontal = 8.dp, vertical = 5.dp)
                .testTag("status_start_button"),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Rounded.Apps, contentDescription = "Start Menu", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("NEXUS", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        }

        Spacer(Modifier.width(6.dp))

        // Workspaces indicator
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            for (idx in 0 until workspaceCount) {
                val active = idx == activeWorkspace
                Box(
                    modifier = Modifier
                        .size(width = if (active) 26.dp else 20.dp, height = 22.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(
                            if (active) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                        )
                        .clickable { onSelectWorkspace(idx) }
                        .testTag("workspace_pill_${idx + 1}"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "${idx + 1}",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (active) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        Spacer(Modifier.weight(1f))

        // Status area (tap to open Notification Center)
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .clickable(onClick = onToggleNotificationCenter)
                .padding(horizontal = 6.dp, vertical = 4.dp)
                .testTag("status_notification_trigger"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (showRam && ramPercent != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Memory, contentDescription = "RAM", tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(13.dp))
                    Spacer(Modifier.width(2.dp))
                    Text("$ramPercent%", fontFamily = JetBrainsMonoFamily, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    if (isCharging) Icons.Rounded.BatteryChargingFull else Icons.Rounded.BatteryStd,
                    contentDescription = "Battery",
                    tint = if (isCharging) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = if (batteryPercent >= 0) "$batteryPercent%" else "--",
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 10.sp
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(timeText, fontFamily = JetBrainsMonoFamily, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Text(dateText, fontSize = 8.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Box(contentAlignment = Alignment.TopEnd) {
                Icon(Icons.Rounded.Notifications, contentDescription = "Notifications", modifier = Modifier.size(16.dp))
                if (notificationCount > 0) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary)
                    )
                }
            }
        }
    }
}

@Composable
fun TaskbarDock(
    dockPins: List<String>,
    runningWindows: List<DesktopWindow>,
    focusedWindowId: String?,
    themeConfig: DesktopThemeConfig,
    customIconMap: Map<String, String>,
    onToggleStartMenu: () -> Unit,
    onOpenBuiltin: (BuiltinAppId) -> Unit,
    onOpenAndroid: (String) -> Unit,
    onFocusOrToggleWindow: (DesktopWindow) -> Unit,
    modifier: Modifier = Modifier
) {
    val isHorizontal = themeConfig.dockPosition == DockPosition.BOTTOM
    val shape = RoundedCornerShape(18.dp)
    val bgColor = MaterialTheme.colorScheme.surface.copy(alpha = themeConfig.dockAlpha)

    val containerModifier = modifier
        .clip(shape)
        .background(bgColor)
        .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f), shape)
        .padding(horizontal = 8.dp, vertical = 6.dp)
        .testTag("taskbar_dock")

    val dockItemsContent: @Composable () -> Unit = {
        // App Launcher button
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.22f))
                .clickable(onClick = onToggleStartMenu)
                .testTag("dock_start_button"),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Rounded.Apps, contentDescription = "All Apps", tint = MaterialTheme.colorScheme.primary)
        }

        // Pinned dock apps
        dockPins.forEach { key ->
            val builtin = BuiltinAppId.entries.find { it.id == key }
            val matchingWin = builtin?.let { b -> runningWindows.find { it.appId == b } }
            val isRunning = matchingWin != null
            val isFocused = matchingWin != null && matchingWin.windowId == focusedWindowId && !matchingWin.isMinimized

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (isFocused) MaterialTheme.colorScheme.primary.copy(alpha = 0.2f) else Color.Transparent)
                    .clickable {
                        if (matchingWin != null) onFocusOrToggleWindow(matchingWin)
                        else if (builtin != null) onOpenBuiltin(builtin)
                        else onOpenAndroid(key)
                    }
                    .padding(4.dp)
                    .testTag("dock_pin_$key")
            ) {
                NexusAppIcon(
                    builtinAppId = builtin,
                    androidPackageName = if (builtin == null) key else null,
                    customIconUri = customIconMap[key],
                    size = 38.dp
                )
                Spacer(Modifier.height(2.dp))
                Box(
                    modifier = Modifier
                        .size(width = if (isFocused) 14.dp else 5.dp, height = 3.dp)
                        .clip(CircleShape)
                        .background(
                            when {
                                isFocused -> MaterialTheme.colorScheme.primary
                                isRunning -> MaterialTheme.colorScheme.secondary
                                else -> Color.Transparent
                            }
                        )
                )
            }
        }

        // Extra running/minimized windows not already in dock pins
        runningWindows.filter { w -> w.appId.id !in dockPins }.forEach { win ->
            val isFocused = win.windowId == focusedWindowId && !win.isMinimized
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (isFocused) MaterialTheme.colorScheme.primary.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                    .clickable { onFocusOrToggleWindow(win) }
                    .padding(4.dp)
                    .testTag("dock_running_${win.appId.id}")
            ) {
                NexusAppIcon(
                    builtinAppId = win.appId,
                    customIconUri = customIconMap[win.appId.id],
                    size = 36.dp
                )
                Spacer(Modifier.height(2.dp))
                Box(
                    modifier = Modifier
                        .size(width = if (isFocused) 14.dp else 6.dp, height = 3.dp)
                        .clip(CircleShape)
                        .background(if (win.isMinimized) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary)
                )
            }
        }
    }

    if (isHorizontal) {
        Row(
            modifier = containerModifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            dockItemsContent()
        }
    } else {
        Column(
            modifier = containerModifier.verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            dockItemsContent()
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DesktopShortcutIcon(
    shortcut: DesktopShortcut,
    themeConfig: DesktopThemeConfig,
    customIconMap: Map<String, String>,
    locked: Boolean,
    onOpen: () -> Unit,
    onRename: (String) -> Unit,
    onMoveOrder: (Int) -> Unit,
    onRemove: () -> Unit
) {
    var menuOpen by remember { mutableStateOf(false) }
    var renameDialogOpen by remember { mutableStateOf(false) }
    var labelDraft by remember(shortcut.label) { mutableStateOf(shortcut.label) }
    val appKey = shortcut.builtinAppId?.id ?: shortcut.androidPackageName.orEmpty()

    Box(contentAlignment = Alignment.Center) {
        Column(
            modifier = Modifier
                .width((themeConfig.iconSizeDp + 24).dp)
                .clip(RoundedCornerShape(12.dp))
                .combinedClickable(
                    onClick = onOpen,
                    onLongClick = { if (!locked) menuOpen = true }
                )
                .padding(6.dp)
                .testTag("desktop_shortcut_${shortcut.id}"),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            NexusAppIcon(
                builtinAppId = shortcut.builtinAppId,
                androidPackageName = shortcut.androidPackageName,
                customIconUri = shortcut.customIconUri ?: customIconMap[appKey],
                size = themeConfig.iconSizeDp.dp
            )
            if (themeConfig.showIconLabels) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = shortcut.label,
                    fontSize = 11.sp,
                    color = Color.White,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    lineHeight = 13.sp
                )
            }
        }

        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            DropdownMenuItem(
                text = { Text("Rename") },
                leadingIcon = { Icon(Icons.Rounded.DriveFileRenameOutline, contentDescription = null) },
                onClick = { menuOpen = false; renameDialogOpen = true }
            )
            DropdownMenuItem(
                text = { Text("Move Earlier") },
                onClick = { onMoveOrder(-1); menuOpen = false }
            )
            DropdownMenuItem(
                text = { Text("Move Later") },
                onClick = { onMoveOrder(1); menuOpen = false }
            )
            DropdownMenuItem(
                text = { Text("Remove Shortcut") },
                leadingIcon = { Icon(Icons.Rounded.Delete, contentDescription = null) },
                onClick = { onRemove(); menuOpen = false }
            )
        }
    }

    if (renameDialogOpen) {
        AlertDialog(
            onDismissRequest = { renameDialogOpen = false },
            title = { Text("Rename Shortcut") },
            text = { OutlinedTextField(value = labelDraft, onValueChange = { labelDraft = it }, singleLine = true) },
            confirmButton = {
                Button(onClick = {
                    onRename(labelDraft)
                    renameDialogOpen = false
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { renameDialogOpen = false }) { Text("Cancel") } }
        )
    }
}

@Composable
fun DesktopContextMenuCard(
    widgetEditMode: Boolean,
    onOpenBuiltin: (BuiltinAppId) -> Unit,
    onToggleWidgetEdit: () -> Unit,
    onSwitchNextWorkspace: () -> Unit,
    onClose: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
        tonalElevation = 10.dp,
        shadowElevation = 16.dp,
        modifier = Modifier
            .width(230.dp)
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
            .testTag("desktop_context_menu")
    ) {
        Column(modifier = Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Desktop Actions", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f))
                Icon(Icons.Rounded.Close, contentDescription = "Close", modifier = Modifier.size(16.dp).clickable(onClick = onClose))
            }
            ContextMenuRow(Icons.Rounded.Terminal, "Open Terminal") { onOpenBuiltin(BuiltinAppId.TERMINAL) }
            ContextMenuRow(Icons.Rounded.Widgets, if (widgetEditMode) "Done Editing Widgets" else "Arrange / Edit Widgets") {
                onToggleWidgetEdit()
            }
            ContextMenuRow(Icons.Rounded.Wallpaper, "Change Wallpaper") { onOpenBuiltin(BuiltinAppId.SETTINGS) }
            ContextMenuRow(Icons.Rounded.Settings, "Desktop Settings") { onOpenBuiltin(BuiltinAppId.SETTINGS) }
            ContextMenuRow(Icons.Rounded.Apps, "Next Workspace") { onSwitchNextWorkspace(); onClose() }
        }
    }
}

@Composable
private fun ContextMenuRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(10.dp))
        Text(label, fontSize = 13.sp)
    }
}
