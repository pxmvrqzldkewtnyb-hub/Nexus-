package com.nexus.desktop.monitor

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.theme.JetBrainsMonoFamily
import kotlinx.coroutines.delay

@Composable
fun SystemMonitorApp() {
    val context = LocalContext.current
    var snapshot by remember { mutableStateOf(SystemMetricsProvider.capture(context)) }
    val ramHistory = remember { mutableStateListOf<Float>() }
    val heapHistory = remember { mutableStateListOf<Float>() }

    LaunchedEffect(Unit) {
        while (true) {
            val s = SystemMetricsProvider.capture(context)
            snapshot = s
            ramHistory.add(s.ramUsagePercent)
            if (ramHistory.size > 30) ramHistory.removeAt(0)
            heapHistory.add((s.appHeapUsedMb.toFloat() / s.appHeapMaxMb.toFloat()).coerceIn(0f, 1f))
            if (heapHistory.size > 30) heapHistory.removeAt(0)
            delay(1500)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Live Sparkline Graph Card
        MonitorCard(title = "System RAM & App Heap History") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    "System RAM: ${(snapshot.ramUsagePercent * 100).toInt()}%",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    "NEXUS Heap: ${snapshot.appHeapUsedMb}/${snapshot.appHeapMaxMb} MB",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
            Spacer(Modifier.height(8.dp))
            DualSparklineChart(
                primarySeries = ramHistory,
                secondarySeries = heapHistory,
                primaryColor = MaterialTheme.colorScheme.primary,
                secondaryColor = MaterialTheme.colorScheme.secondary,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(100.dp)
            )
        }

        // Memory Breakdown
        MonitorCard(title = "Memory (ActivityManager)") {
            Text(
                "${snapshot.usedRamMb} MB used / ${snapshot.totalRamMb} MB total (${snapshot.availableRamMb} MB free)",
                style = MaterialTheme.typography.bodySmall,
                fontFamily = JetBrainsMonoFamily
            )
            Spacer(Modifier.height(6.dp))
            LinearProgressIndicator(
                progress = { snapshot.ramUsagePercent },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp))
            )
            if (snapshot.isLowMemory) {
                Spacer(Modifier.height(4.dp))
                Text("Android Low-Memory warning active", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
        }

        // Storage
        MonitorCard(title = "Internal Storage (StatFs)") {
            Text(
                String.format("%.1f GB free of %.1f GB (%.0f%% used)", snapshot.freeStorageGb, snapshot.totalStorageGb, snapshot.storageUsagePercent * 100f),
                style = MaterialTheme.typography.bodySmall,
                fontFamily = JetBrainsMonoFamily
            )
            Spacer(Modifier.height(6.dp))
            LinearProgressIndicator(
                progress = { snapshot.storageUsagePercent },
                color = MaterialTheme.colorScheme.secondary,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp))
            )
        }

        // Battery
        MonitorCard(title = "Battery & Power") {
            val status = if (snapshot.isCharging) "Charging" else "Discharging"
            val temp = snapshot.batteryTempC?.let { String.format("%.1f°C", it) } ?: "N/A"
            Text(
                "Level: ${if (snapshot.batteryPercent >= 0) "${snapshot.batteryPercent}%" else "Unavailable"} • $status • Temp: $temp",
                style = MaterialTheme.typography.bodySmall,
                fontFamily = JetBrainsMonoFamily
            )
        }

        // CPU & Device
        MonitorCard(title = "CPU & Hardware Info") {
            val cpuStatText = snapshot.cpuUsageEstimatePercent?.let {
                "${(it * 100).toInt()}% (from /proc/stat)"
            } ?: "Restricted by Android SELinux (cores active: ${snapshot.cpuCores})"
            Text("Device: ${snapshot.deviceLabel}", style = MaterialTheme.typography.bodySmall)
            Text("OS: ${snapshot.androidVersionLabel}", style = MaterialTheme.typography.bodySmall)
            Text("CPU: ${snapshot.cpuModel} (${snapshot.cpuCores} cores)", style = MaterialTheme.typography.bodySmall)
            Text("CPU Load: $cpuStatText", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("ABIs: ${snapshot.abiLabel}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun MonitorCard(
    title: String,
    content: @Composable () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(title, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(6.dp))
            content()
        }
    }
}

@Composable
private fun DualSparklineChart(
    primarySeries: List<Float>,
    secondarySeries: List<Float>,
    primaryColor: Color,
    secondaryColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Color.Black.copy(alpha = 0.3f))
            .padding(6.dp)
    ) {
        // Horizontal grid lines
        listOf(0.25f, 0.5f, 0.75f).forEach { frac ->
            val y = size.height * frac
            drawLine(
                color = Color.White.copy(alpha = 0.08f),
                start = Offset(0f, y),
                end = Offset(size.width, y),
                strokeWidth = 1f
            )
        }

        fun drawSeries(series: List<Float>, color: Color, fill: Boolean) {
            if (series.size < 2) return
            val path = Path()
            val stepX = size.width / (series.size - 1).coerceAtLeast(1)
            series.forEachIndexed { idx, v ->
                val x = idx * stepX
                val y = size.height * (1f - v.coerceIn(0f, 1f))
                if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            if (fill) {
                val fillPath = Path().apply {
                    addPath(path)
                    lineTo(size.width, size.height)
                    lineTo(0f, size.height)
                    close()
                }
                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(listOf(color.copy(alpha = 0.28f), Color.Transparent))
                )
            }
            drawPath(
                path = path,
                color = color,
                style = Stroke(width = 3f, cap = StrokeCap.Round)
            )
        }

        drawSeries(primarySeries, primaryColor, true)
        drawSeries(secondarySeries, secondaryColor, false)
    }
}
