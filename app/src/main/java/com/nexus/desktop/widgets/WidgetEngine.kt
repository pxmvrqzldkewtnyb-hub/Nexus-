package com.nexus.desktop.widgets

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.WbCloudy
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.theme.JetBrainsMonoFamily
import com.nexus.desktop.applications.MusicPlaybackService
import com.nexus.desktop.applications.MusicPlayerCoordinator
import com.nexus.desktop.clock.AnalogClockCanvas
import com.nexus.desktop.common.BuiltinAppId
import com.nexus.desktop.common.CalendarEvent
import com.nexus.desktop.common.DesktopWidget
import com.nexus.desktop.common.NoteDocument
import com.nexus.desktop.common.WidgetType
import com.nexus.desktop.monitor.SystemMetricsSnapshot
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun DesktopWidgetView(
    widget: DesktopWidget,
    nowMillis: Long,
    metrics: SystemMetricsSnapshot,
    notes: List<NoteDocument>,
    events: List<CalendarEvent>,
    isEditMode: Boolean,
    desktopWidthDp: Float,
    desktopHeightDp: Float,
    onMoveWidget: (String, Float, Float) -> Unit,
    onResizeWidget: (String, Float, Float) -> Unit,
    onRemoveWidget: (String) -> Unit,
    onUpdateWidget: (DesktopWidget) -> Unit,
    onOpenApp: (BuiltinAppId) -> Unit
) {
    val density = LocalDensity.current
    var showConfigDialog by remember { mutableStateOf(false) }

    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier = Modifier
            .offset {
                with(density) {
                    IntOffset(widget.xDp.dp.toPx().roundToInt(), widget.yDp.dp.toPx().roundToInt())
                }
            }
            .size(widget.widthDp.dp, widget.heightDp.dp)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surface.copy(alpha = widget.alpha))
            .border(
                width = if (isEditMode) 1.5.dp else 1.dp,
                color = if (isEditMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
                shape = shape
            )
            .then(
                if (isEditMode) {
                    Modifier.pointerInput(widget.id) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            with(density) {
                                onMoveWidget(widget.id, dragAmount.x.toDp().value, dragAmount.y.toDp().value)
                            }
                        }
                    }
                } else Modifier
            )
            .padding(12.dp)
            .testTag("widget_${widget.id}")
    ) {
        WidgetContent(
            widget = widget,
            nowMillis = nowMillis,
            metrics = metrics,
            notes = notes,
            events = events,
            onOpenApp = onOpenApp
        )

        if (isEditMode) {
            Row(
                modifier = Modifier.align(Alignment.TopEnd),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .clickable { showConfigDialog = true },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Settings, contentDescription = "Configure widget", modifier = Modifier.size(14.dp))
                }
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.error.copy(alpha = 0.85f))
                        .clickable { onRemoveWidget(widget.id) },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Remove widget", tint = androidx.compose.ui.graphics.Color.White, modifier = Modifier.size(14.dp))
                }
            }

            // Resize Handle
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(24.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.25f))
                    .pointerInput(widget.id) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            with(density) {
                                onResizeWidget(widget.id, dragAmount.x.toDp().value, dragAmount.y.toDp().value)
                            }
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.DragHandle, contentDescription = "Resize widget", modifier = Modifier.size(14.dp))
            }
        }
    }

    if (showConfigDialog) {
        WidgetConfigDialog(
            widget = widget,
            onSave = {
                onUpdateWidget(it)
                showConfigDialog = false
            },
            onDismiss = { showConfigDialog = false }
        )
    }
}

@Composable
private fun WidgetContent(
    widget: DesktopWidget,
    nowMillis: Long,
    metrics: SystemMetricsSnapshot,
    notes: List<NoteDocument>,
    events: List<CalendarEvent>,
    onOpenApp: (BuiltinAppId) -> Unit
) {
    val context = LocalContext.current
    val title = widget.customTitle.ifBlank { widget.type.title }

    when (widget.type) {
        WidgetType.DIGITAL_CLOCK -> {
            val use24 = widget.configValue != "12h"
            val timeFmt = SimpleDateFormat(if (use24) "HH:mm" else "hh:mm a", Locale.getDefault())
            val dateFmt = SimpleDateFormat("EEEE, MMM d", Locale.getDefault())
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable { onOpenApp(BuiltinAppId.CLOCK) },
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = timeFmt.format(Date(nowMillis)),
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = if (widget.compactMode) 24.sp else 32.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = dateFmt.format(Date(nowMillis)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        WidgetType.ANALOG_CLOCK -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable { onOpenApp(BuiltinAppId.CLOCK) },
                contentAlignment = Alignment.Center
            ) {
                AnalogClockCanvas(
                    timeMillis = nowMillis,
                    primaryColor = MaterialTheme.colorScheme.primary,
                    secondaryColor = MaterialTheme.colorScheme.secondary,
                    faceColor = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.size((widget.heightDp - 24f).coerceIn(56f, 120f).dp)
                )
            }
        }

        WidgetType.CALENDAR -> {
            val todayIso = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(nowMillis))
            val todayEvents = events.filter { it.dateIso == todayIso }
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable { onOpenApp(BuiltinAppId.CALENDAR) }
            ) {
                Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                Text(SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(Date(nowMillis)), fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                if (todayEvents.isEmpty()) {
                    Text("No events today", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    todayEvents.take(2).forEach { ev ->
                        Text("${ev.timeText} • ${ev.title}", style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }

        WidgetType.NOTES -> {
            val topNote = notes.firstOrNull()
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable { onOpenApp(BuiltinAppId.NOTES) }
            ) {
                Text(topNote?.title ?: title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = topNote?.content?.take(120) ?: "Tap to create a note...",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        WidgetType.BATTERY -> {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable { onOpenApp(BuiltinAppId.SYSTEM_MONITOR) },
                verticalArrangement = Arrangement.Center
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        if (metrics.isCharging) Icons.Rounded.BatteryChargingFull else Icons.Rounded.BatteryStd,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("${metrics.batteryPercent}%", fontFamily = JetBrainsMonoFamily, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                }
                Text(
                    if (metrics.isCharging) "Charging" else "Battery",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        WidgetType.STORAGE -> {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable { onOpenApp(BuiltinAppId.FILE_MANAGER) },
                verticalArrangement = Arrangement.Center
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Storage, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Storage", style = MaterialTheme.typography.labelMedium)
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    String.format("%.1f GB free", metrics.freeStorageGb),
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(4.dp))
                LinearProgressIndicator(
                    progress = { metrics.storageUsagePercent },
                    modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp))
                )
            }
        }

        WidgetType.MEMORY_MONITOR -> {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable { onOpenApp(BuiltinAppId.SYSTEM_MONITOR) },
                verticalArrangement = Arrangement.Center
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                    Text("${(metrics.ramUsagePercent * 100).toInt()}%", fontFamily = JetBrainsMonoFamily, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(4.dp))
                LinearProgressIndicator(
                    progress = { metrics.ramUsagePercent },
                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp))
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "${metrics.usedRamMb} MB / ${metrics.totalRamMb} MB • App ${metrics.appHeapUsedMb} MB",
                    fontFamily = JetBrainsMonoFamily,
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        WidgetType.WEATHER -> {
            val parts = widget.configValue.split("|")
            val city = parts.getOrNull(0)?.takeIf { it.isNotBlank() } ?: "Local Station"
            val cond = parts.getOrNull(1)?.takeIf { it.isNotBlank() } ?: "21°C • Clear (Manual)"
            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.WbCloudy, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(30.dp))
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(city, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(cond, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        WidgetType.MUSIC_PLAYER -> {
            val musicState by MusicPlayerCoordinator.state.collectAsStateWithLifecycle()
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable { onOpenApp(BuiltinAppId.MUSIC_PLAYER) },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        musicState.currentTrack?.title ?: "NEXUS Audio",
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        musicState.currentTrack?.artist ?: "Tap to open player",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = { MusicPlayerCoordinator.sendCommand(context, MusicPlaybackService.ACTION_TOGGLE) }) {
                    Icon(if (musicState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, contentDescription = "Play/Pause")
                }
                IconButton(onClick = { MusicPlayerCoordinator.sendCommand(context, MusicPlaybackService.ACTION_NEXT) }) {
                    Icon(Icons.Rounded.SkipNext, contentDescription = "Next")
                }
            }
        }

        WidgetType.SYSTEM_INFO -> {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable { onOpenApp(BuiltinAppId.SYSTEM_MONITOR) },
                verticalArrangement = Arrangement.Center
            ) {
                Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                Text("${metrics.deviceLabel} • ${metrics.cpuCores} cores", style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(metrics.androidVersionLabel, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun WidgetConfigDialog(
    widget: DesktopWidget,
    onSave: (DesktopWidget) -> Unit,
    onDismiss: () -> Unit
) {
    var titleDraft by remember { mutableStateOf(widget.customTitle) }
    var configDraft by remember { mutableStateOf(widget.configValue) }
    var alphaDraft by remember { mutableFloatStateOf(widget.alpha) }
    var compactDraft by remember { mutableStateOf(widget.compactMode) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Configure ${widget.type.title}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = titleDraft,
                    onValueChange = { titleDraft = it },
                    label = { Text("Custom Title (optional)") },
                    singleLine = true
                )
                if (widget.type == WidgetType.WEATHER) {
                    OutlinedTextField(
                        value = configDraft,
                        onValueChange = { configDraft = it },
                        label = { Text("City|Condition (e.g. Tokyo|18°C Clear)") },
                        singleLine = true
                    )
                } else if (widget.type == WidgetType.DIGITAL_CLOCK) {
                    OutlinedTextField(
                        value = configDraft,
                        onValueChange = { configDraft = it },
                        label = { Text("Format ('24h' or '12h')") },
                        singleLine = true
                    )
                }
                Text("Transparency: ${(alphaDraft * 100).toInt()}%", style = MaterialTheme.typography.bodySmall)
                Slider(value = alphaDraft, onValueChange = { alphaDraft = it }, valueRange = 0.35f..1f)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = compactDraft, onCheckedChange = { compactDraft = it })
                    Text("Compact mode")
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                onSave(
                    widget.copy(
                        customTitle = titleDraft.trim(),
                        configValue = configDraft.trim(),
                        alpha = alphaDraft,
                        compactMode = compactDraft
                    )
                )
            }) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
