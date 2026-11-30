package com.nexus.desktop.clock

import android.content.Intent
import android.media.AudioManager
import android.media.ToneGenerator
import android.provider.AlarmClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.JetBrainsMonoFamily
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun ClockApp(
    onNotify: (title: String, msg: String) -> Unit
) {
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Clock", "Stopwatch", "Timer", "World")

    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            delay(500)
        }
    }

    // Stopwatch state
    var swRunning by remember { mutableStateOf(false) }
    var swElapsedMs by remember { mutableLongStateOf(0L) }
    val swLaps = remember { mutableStateListOf<String>() }
    LaunchedEffect(swRunning) {
        var last = System.currentTimeMillis()
        while (swRunning) {
            delay(50)
            val cur = System.currentTimeMillis()
            swElapsedMs += (cur - last)
            last = cur
        }
    }

    // Timer state
    var timerTotalSec by remember { mutableIntStateOf(60) }
    var timerRemainingSec by remember { mutableIntStateOf(60) }
    var timerRunning by remember { mutableStateOf(false) }
    LaunchedEffect(timerRunning) {
        while (timerRunning && timerRemainingSec > 0) {
            delay(1000)
            timerRemainingSec--
            if (timerRemainingSec == 0) {
                timerRunning = false
                onNotify("Timer Finished", "NEXUS Clock countdown reached 00:00")
                runCatching {
                    val tg = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 80)
                    tg.startTone(ToneGenerator.TONE_PROP_BEEP2, 500)
                }
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        ScrollableTabRow(
            selectedTabIndex = selectedTab,
            edgePadding = 8.dp,
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
        ) {
            tabs.forEachIndexed { idx, label ->
                Tab(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx },
                    text = { Text(label, fontSize = 12.sp) }
                )
            }
        }

        when (selectedTab) {
            0 -> {
                val timeFmt = remember { SimpleDateFormat("HH:mm:ss", Locale.getDefault()) }
                val dateFmt = remember { SimpleDateFormat("EEEE, MMM d, yyyy", Locale.getDefault()) }
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    AnalogClockCanvas(
                        timeMillis = nowMillis,
                        primaryColor = MaterialTheme.colorScheme.primary,
                        secondaryColor = MaterialTheme.colorScheme.secondary,
                        faceColor = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.size(160.dp)
                    )
                    Text(
                        text = timeFmt.format(Date(nowMillis)),
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 32.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = dateFmt.format(Date(nowMillis)),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(onClick = {
                        val intent = Intent(AlarmClock.ACTION_SHOW_ALARMS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        runCatching { context.startActivity(intent) }
                            .onFailure { onNotify("Clock", "System Alarms app unavailable on this device.") }
                    }) {
                        Icon(Icons.Rounded.Alarm, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Open System Alarms")
                    }
                }
            }

            1 -> {
                val formatted = formatStopwatch(swElapsedMs)
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = formatted,
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 34.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(onClick = { swRunning = !swRunning }) {
                            Icon(if (swRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text(if (swRunning) "Pause" else "Start")
                        }
                        OutlinedButton(onClick = {
                            if (swElapsedMs > 0) swLaps.add(0, "Lap ${swLaps.size + 1}: $formatted")
                        }) {
                            Icon(Icons.Rounded.Flag, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text("Lap")
                        }
                        OutlinedButton(onClick = {
                            swRunning = false
                            swElapsedMs = 0L
                            swLaps.clear()
                        }) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null)
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    LazyColumn(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(swLaps) { lap ->
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(lap, fontFamily = JetBrainsMonoFamily, modifier = Modifier.padding(10.dp))
                            }
                        }
                    }
                }
            }

            2 -> {
                val mm = timerRemainingSec / 60
                val ss = timerRemainingSec % 60
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = String.format("%02d:%02d", mm, ss),
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 40.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(30 to "30s", 60 to "1m", 300 to "5m", 900 to "15m").forEach { (sec, label) ->
                            OutlinedButton(onClick = {
                                timerRunning = false
                                timerTotalSec = sec
                                timerRemainingSec = sec
                            }) { Text(label) }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(onClick = {
                            if (timerRemainingSec == 0) timerRemainingSec = timerTotalSec
                            timerRunning = !timerRunning
                        }) {
                            Text(if (timerRunning) "Pause" else "Start")
                        }
                        OutlinedButton(onClick = {
                            timerRunning = false
                            timerRemainingSec = timerTotalSec
                        }) { Text("Reset") }
                    }
                }
            }

            3 -> {
                val zones = listOf(
                    "UTC" to "UTC",
                    "New York" to "America/New_York",
                    "London" to "Europe/London",
                    "Berlin" to "Europe/Berlin",
                    "Tokyo" to "Asia/Tokyo",
                    "Singapore" to "Asia/Singapore",
                    "Sydney" to "Australia/Sydney"
                )
                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(zones) { (city, tzId) ->
                        val tz = TimeZone.getTimeZone(tzId)
                        val fmt = SimpleDateFormat("HH:mm  (EEE, MMM d)", Locale.getDefault()).apply {
                            timeZone = tz
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(city, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                                Text(
                                    fmt.format(Date(nowMillis)),
                                    fontFamily = JetBrainsMonoFamily,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AnalogClockCanvas(
    timeMillis: Long,
    primaryColor: Color,
    secondaryColor: Color,
    faceColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val radius = size.minDimension / 2f
        val center = Offset(size.width / 2f, size.height / 2f)

        drawCircle(color = faceColor.copy(alpha = 0.65f), radius = radius, center = center)
        drawCircle(color = primaryColor.copy(alpha = 0.7f), radius = radius, center = center, style = Stroke(width = 3f))

        for (i in 0 until 12) {
            val angle = Math.toRadians((i * 30 - 90).toDouble())
            val start = Offset(
                center.x + (radius * 0.82f * cos(angle)).toFloat(),
                center.y + (radius * 0.82f * sin(angle)).toFloat()
            )
            val end = Offset(
                center.x + (radius * 0.93f * cos(angle)).toFloat(),
                center.y + (radius * 0.93f * sin(angle)).toFloat()
            )
            drawLine(color = Color.White.copy(alpha = 0.6f), start = start, end = end, strokeWidth = if (i % 3 == 0) 4f else 2f)
        }

        val cal = Calendar.getInstance().apply { timeInMillis = timeMillis }
        val sec = cal.get(Calendar.SECOND)
        val min = cal.get(Calendar.MINUTE)
        val hr = cal.get(Calendar.HOUR)

        val hrAngle = Math.toRadians(((hr + min / 60f) * 30f - 90f).toDouble())
        val minAngle = Math.toRadians(((min + sec / 60f) * 6f - 90f).toDouble())
        val secAngle = Math.toRadians((sec * 6f - 90f).toDouble())

        drawLine(
            color = Color.White,
            start = center,
            end = Offset(center.x + (radius * 0.50f * cos(hrAngle)).toFloat(), center.y + (radius * 0.50f * sin(hrAngle)).toFloat()),
            strokeWidth = 6f,
            cap = StrokeCap.Round
        )
        drawLine(
            color = primaryColor,
            start = center,
            end = Offset(center.x + (radius * 0.72f * cos(minAngle)).toFloat(), center.y + (radius * 0.72f * sin(minAngle)).toFloat()),
            strokeWidth = 4f,
            cap = StrokeCap.Round
        )
        drawLine(
            color = secondaryColor,
            start = center,
            end = Offset(center.x + (radius * 0.80f * cos(secAngle)).toFloat(), center.y + (radius * 0.80f * sin(secAngle)).toFloat()),
            strokeWidth = 2f,
            cap = StrokeCap.Round
        )
        drawCircle(color = secondaryColor, radius = 5f, center = center)
    }
}

private fun formatStopwatch(ms: Long): String {
    val totalSec = ms / 1000
    val mins = totalSec / 60
    val secs = totalSec % 60
    val centis = (ms % 1000) / 10
    return String.format("%02d:%02d.%02d", mins, secs, centis)
}
