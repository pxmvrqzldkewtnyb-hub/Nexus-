package com.nexus.desktop.monitor

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import java.io.File

data class SystemMetricsSnapshot(
    val totalRamMb: Long,
    val availableRamMb: Long,
    val usedRamMb: Long,
    val ramUsagePercent: Float,
    val isLowMemory: Boolean,
    val appHeapUsedMb: Long,
    val appHeapMaxMb: Long,
    val totalStorageGb: Float,
    val freeStorageGb: Float,
    val storageUsagePercent: Float,
    val batteryPercent: Int,
    val isCharging: Boolean,
    val batteryTempC: Float?,
    val cpuCores: Int,
    val cpuModel: String,
    val cpuUsageEstimatePercent: Float?, // null if SELinux restricts /proc/stat
    val deviceLabel: String,
    val androidVersionLabel: String,
    val abiLabel: String
)

object SystemMetricsProvider {

    private var prevCpuTotal: Long = 0L
    private var prevCpuIdle: Long = 0L

    fun capture(context: Context): SystemMetricsSnapshot {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am.getMemoryInfo(memInfo)

        val totalRamMb = (memInfo.totalMem / (1024L * 1024L)).coerceAtLeast(1L)
        val availRamMb = memInfo.availMem / (1024L * 1024L)
        val usedRamMb = (totalRamMb - availRamMb).coerceAtLeast(0L)
        val ramPercent = (usedRamMb.toFloat() / totalRamMb.toFloat()).coerceIn(0f, 1f)

        val rt = Runtime.getRuntime()
        val appUsedMb = (rt.totalMemory() - rt.freeMemory()) / (1024L * 1024L)
        val appMaxMb = (rt.maxMemory() / (1024L * 1024L)).coerceAtLeast(1L)

        val stat = StatFs(Environment.getDataDirectory().path)
        val totalBytes = stat.totalBytes.toFloat().coerceAtLeast(1f)
        val availBytes = stat.availableBytes.toFloat()
        val totalGb = totalBytes / (1024f * 1024f * 1024f)
        val freeGb = availBytes / (1024f * 1024f * 1024f)
        val storagePercent = ((totalBytes - availBytes) / totalBytes).coerceIn(0f, 1f)

        val batIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = batIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val batteryPct = if (level >= 0 && scale > 0) ((level * 100f) / scale).toInt() else -1
        val status = batIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        val tempTenths = batIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, -1) ?: -1
        val tempC = if (tempTenths > 0) tempTenths / 10f else null

        val cpuModel = readCpuHardwareModel()
        val cpuPct = readCpuUsageOrNull()

        return SystemMetricsSnapshot(
            totalRamMb = totalRamMb,
            availableRamMb = availRamMb,
            usedRamMb = usedRamMb,
            ramUsagePercent = ramPercent,
            isLowMemory = memInfo.lowMemory,
            appHeapUsedMb = appUsedMb,
            appHeapMaxMb = appMaxMb,
            totalStorageGb = totalGb,
            freeStorageGb = freeGb,
            storageUsagePercent = storagePercent,
            batteryPercent = batteryPct,
            isCharging = isCharging,
            batteryTempC = tempC,
            cpuCores = Runtime.getRuntime().availableProcessors(),
            cpuModel = cpuModel,
            cpuUsageEstimatePercent = cpuPct,
            deviceLabel = "${Build.MANUFACTURER} ${Build.MODEL}",
            androidVersionLabel = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
            abiLabel = Build.SUPPORTED_ABIS.joinToString(", ")
        )
    }

    private fun readCpuHardwareModel(): String {
        return runCatching {
            val file = File("/proc/cpuinfo")
            if (!file.canRead()) return@runCatching Build.HARDWARE
            val lines = file.readLines()
            lines.firstOrNull { it.startsWith("Hardware", true) || it.startsWith("model name", true) }
                ?.substringAfter(":")
                ?.trim()
                ?.takeIf { it.isNotBlank() }
                ?: Build.HARDWARE
        }.getOrDefault(Build.HARDWARE)
    }

    private fun readCpuUsageOrNull(): Float? {
        return runCatching {
            val file = File("/proc/stat")
            if (!file.canRead()) return@runCatching null
            val firstLine = file.bufferedReader().use { it.readLine() } ?: return@runCatching null
            if (!firstLine.startsWith("cpu ")) return@runCatching null
            val nums = firstLine.trim().split(Regex("\\s+")).drop(1).mapNotNull { it.toLongOrNull() }
            if (nums.size < 4) return@runCatching null
            val idle = nums[3] + (nums.getOrNull(4) ?: 0L)
            val total = nums.sum()
            if (prevCpuTotal == 0L) {
                prevCpuTotal = total
                prevCpuIdle = idle
                return@runCatching null
            }
            val dTotal = (total - prevCpuTotal).coerceAtLeast(1L)
            val dIdle = (idle - prevCpuIdle).coerceAtLeast(0L)
            prevCpuTotal = total
            prevCpuIdle = idle
            ((dTotal - dIdle).toFloat() / dTotal.toFloat()).coerceIn(0f, 1f)
        }.getOrNull()
    }
}
