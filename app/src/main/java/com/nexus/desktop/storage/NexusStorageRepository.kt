package com.nexus.desktop.storage

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import com.nexus.desktop.common.AnimationPreset
import com.nexus.desktop.common.BuiltinAppId
import com.nexus.desktop.common.CalendarEvent
import com.nexus.desktop.common.CodeStudioSettings
import com.nexus.desktop.common.DesktopSettings
import com.nexus.desktop.common.DesktopShortcut
import com.nexus.desktop.common.DesktopThemeConfig
import com.nexus.desktop.common.DesktopWidget
import com.nexus.desktop.common.DockPosition
import com.nexus.desktop.common.NoteDocument
import com.nexus.desktop.common.TerminalSettings
import com.nexus.desktop.common.WidgetType
import com.nexus.desktop.common.WindowBounds
import com.nexus.desktop.customization.ThemePresets
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

private val Context.nexusDataStore by preferencesDataStore(name = "nexus_meta")

class NexusStorageRepository(private val context: Context) {

    companion object {
        const val CURRENT_SCHEMA_VERSION = 1
        private val KEY_SCHEMA_VERSION = intPreferencesKey("schema_version")
    }

    val dataDir: File = File(context.filesDir, "nexus_data").apply { mkdirs() }
    val homeDir: File = File(context.filesDir, "nexus_home").apply { mkdirs() }
    val iconsDir: File = File(context.filesDir, "nexus_icons").apply { mkdirs() }
    val wallpapersDir: File = File(context.filesDir, "nexus_wallpapers").apply { mkdirs() }

    suspend fun initializeAndMigrate(): Unit = withContext(Dispatchers.IO) {
        val prefs = context.nexusDataStore.data.first()
        val storedVersion = prefs[KEY_SCHEMA_VERSION] ?: 0
        if (storedVersion < CURRENT_SCHEMA_VERSION) {
            seedVirtualLinuxHome()
            context.nexusDataStore.edit { it[KEY_SCHEMA_VERSION] = CURRENT_SCHEMA_VERSION }
        } else {
            seedVirtualLinuxHomeIfMissing()
        }
    }

    private fun seedVirtualLinuxHomeIfMissing() {
        val welcomeFile = File(homeDir, "welcome.txt")
        if (!welcomeFile.exists()) {
            seedVirtualLinuxHome()
        }
    }

    private fun seedVirtualLinuxHome() {
        listOf("Desktop", "Documents", "Downloads", "Music", "Pictures", "Projects", ".config").forEach {
            File(homeDir, it).mkdirs()
        }
        val welcome = File(homeDir, "welcome.txt")
        if (!welcome.exists()) {
            welcome.writeText(
                """
                Welcome to NEXUS Linux Desktop!
                Home Directory: ~/nexus_home
                Type 'help' in Terminal to explore available commands.
                All user projects and documents are stored locally inside your app workspace.
                """.trimIndent()
            )
        }
        val sampleProject = File(homeDir, "Projects/hello_nexus").apply { mkdirs() }
        val mainPy = File(sampleProject, "main.py")
        if (!mainPy.exists()) {
            mainPy.writeText(
                """
                # NEXUS Starter Script
                def greet(user: str) -> str:
                    return f"Hello, {user}! Welcome to NEXUS Code Studio."

                if __name__ == "__main__":
                    print(greet("nexus"))
                """.trimIndent()
            )
        }
        val appKt = File(sampleProject, "App.kt")
        if (!appKt.exists()) {
            appKt.writeText(
                """
                package nexus.sample

                data class SystemBanner(val name: String, val version: String)

                fun main() {
                    val banner = SystemBanner("NEXUS Linux Desktop", "1.0")
                    println("${'$'}{banner.name} v${'$'}{banner.version}")
                }
                """.trimIndent()
            )
        }
        val readmeMd = File(sampleProject, "README.md")
        if (!readmeMd.exists()) {
            readmeMd.writeText(
                "# Hello NEXUS\n\nThis sample project is stored in `Projects/hello_nexus`.\n" +
                    "Use Code Studio to edit files with syntax highlighting, search/replace, and undo/redo."
            )
        }
    }

    private fun writeJsonAtomic(fileName: String, content: String) {
        val target = File(dataDir, fileName)
        val tmp = File(dataDir, "$fileName.tmp")
        tmp.writeText(content)
        if (!tmp.renameTo(target)) {
            target.writeText(content)
            tmp.delete()
        }
    }

    private fun readFileOrNull(fileName: String): String? {
        val file = File(dataDir, fileName)
        return if (file.exists()) runCatching { file.readText() }.getOrNull() else null
    }

    // --- Theme Config & Saved Themes ---
    suspend fun saveActiveTheme(theme: DesktopThemeConfig) = withContext(Dispatchers.IO) {
        writeJsonAtomic("active_theme.json", themeToJson(theme).toString())
    }

    suspend fun loadActiveTheme(): DesktopThemeConfig = withContext(Dispatchers.IO) {
        val raw = readFileOrNull("active_theme.json") ?: return@withContext ThemePresets.NexusMidnight
        runCatching { jsonToTheme(JSONObject(raw)) }.getOrDefault(ThemePresets.NexusMidnight)
    }

    suspend fun saveCustomThemes(themes: List<DesktopThemeConfig>) = withContext(Dispatchers.IO) {
        val arr = JSONArray()
        themes.forEach { arr.put(themeToJson(it)) }
        writeJsonAtomic("saved_themes.json", arr.toString())
    }

    suspend fun loadCustomThemes(): List<DesktopThemeConfig> = withContext(Dispatchers.IO) {
        val raw = readFileOrNull("saved_themes.json") ?: return@withContext emptyList()
        runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { jsonToTheme(arr.getJSONObject(it)) }
        }.getOrDefault(emptyList())
    }

    // --- Desktop Settings ---
    suspend fun saveSettings(settings: DesktopSettings) = withContext(Dispatchers.IO) {
        writeJsonAtomic("desktop_settings.json", settingsToJson(settings).toString())
    }

    suspend fun loadSettings(): DesktopSettings = withContext(Dispatchers.IO) {
        val raw = readFileOrNull("desktop_settings.json") ?: return@withContext DesktopSettings()
        runCatching { jsonToSettings(JSONObject(raw)) }.getOrDefault(DesktopSettings())
    }

    // --- Shortcuts ---
    suspend fun saveShortcuts(shortcuts: List<DesktopShortcut>) = withContext(Dispatchers.IO) {
        val arr = JSONArray()
        shortcuts.forEach { s ->
            arr.put(
                JSONObject().apply {
                    put("id", s.id)
                    put("label", s.label)
                    put("builtinAppId", s.builtinAppId?.id ?: JSONObject.NULL)
                    put("androidPackageName", s.androidPackageName ?: JSONObject.NULL)
                    put("workspaceIndex", s.workspaceIndex)
                    put("order", s.order)
                    put("customIconUri", s.customIconUri ?: JSONObject.NULL)
                }
            )
        }
        writeJsonAtomic("shortcuts.json", arr.toString())
    }

    suspend fun loadShortcuts(): List<DesktopShortcut> = withContext(Dispatchers.IO) {
        val raw = readFileOrNull("shortcuts.json") ?: return@withContext defaultShortcuts()
        runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                val appIdStr = o.optString("builtinAppId", "")
                val pkg = o.optString("androidPackageName", "")
                val iconUri = o.optString("customIconUri", "")
                DesktopShortcut(
                    id = o.getString("id"),
                    label = o.getString("label"),
                    builtinAppId = BuiltinAppId.entries.find { it.id == appIdStr },
                    androidPackageName = pkg.takeIf { it.isNotBlank() && it != "null" },
                    workspaceIndex = o.optInt("workspaceIndex", 0),
                    order = o.optInt("order", i),
                    customIconUri = iconUri.takeIf { it.isNotBlank() && it != "null" }
                )
            }
        }.getOrElse { defaultShortcuts() }
    }

    fun defaultShortcuts(): List<DesktopShortcut> = listOf(
        DesktopShortcut("sc_term", "Terminal", BuiltinAppId.TERMINAL, null, 0, 0),
        DesktopShortcut("sc_code", "Code Studio", BuiltinAppId.CODE_STUDIO, null, 0, 1),
        DesktopShortcut("sc_files", "Files", BuiltinAppId.FILE_MANAGER, null, 0, 2),
        DesktopShortcut("sc_notes", "Notes", BuiltinAppId.NOTES, null, 0, 3),
        DesktopShortcut("sc_monitor", "Sys Monitor", BuiltinAppId.SYSTEM_MONITOR, null, 0, 4),
        DesktopShortcut("sc_settings", "Settings", BuiltinAppId.SETTINGS, null, 0, 5),
        DesktopShortcut("sc_clock", "Clock", BuiltinAppId.CLOCK, null, 1, 0),
        DesktopShortcut("sc_calc", "Calculator", BuiltinAppId.CALCULATOR, null, 1, 1),
        DesktopShortcut("sc_cal", "Calendar", BuiltinAppId.CALENDAR, null, 1, 2),
        DesktopShortcut("sc_music", "Music", BuiltinAppId.MUSIC_PLAYER, null, 1, 3),
        DesktopShortcut("sc_img", "Images", BuiltinAppId.IMAGE_VIEWER, null, 1, 4)
    )

    // --- Dock Pins ---
    suspend fun saveDockPins(pins: List<String>) = withContext(Dispatchers.IO) {
        val arr = JSONArray()
        pins.forEach { arr.put(it) }
        writeJsonAtomic("dock_pins.json", arr.toString())
    }

    suspend fun loadDockPins(): List<String> = withContext(Dispatchers.IO) {
        val raw = readFileOrNull("dock_pins.json")
            ?: return@withContext listOf(
                BuiltinAppId.TERMINAL.id,
                BuiltinAppId.FILE_MANAGER.id,
                BuiltinAppId.CODE_STUDIO.id,
                BuiltinAppId.NOTES.id,
                BuiltinAppId.SETTINGS.id
            )
        runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { arr.getString(it) }
        }.getOrDefault(
            listOf(
                BuiltinAppId.TERMINAL.id,
                BuiltinAppId.FILE_MANAGER.id,
                BuiltinAppId.CODE_STUDIO.id,
                BuiltinAppId.NOTES.id,
                BuiltinAppId.SETTINGS.id
            )
        )
    }

    // --- Widgets ---
    suspend fun saveWidgets(widgets: List<DesktopWidget>) = withContext(Dispatchers.IO) {
        val arr = JSONArray()
        widgets.forEach { w ->
            arr.put(
                JSONObject().apply {
                    put("id", w.id)
                    put("type", w.type.name)
                    put("workspaceIndex", w.workspaceIndex)
                    put("xDp", w.xDp.toDouble())
                    put("yDp", w.yDp.toDouble())
                    put("widthDp", w.widthDp.toDouble())
                    put("heightDp", w.heightDp.toDouble())
                    put("alpha", w.alpha.toDouble())
                    put("compactMode", w.compactMode)
                    put("customTitle", w.customTitle)
                    put("configValue", w.configValue)
                }
            )
        }
        writeJsonAtomic("widgets.json", arr.toString())
    }

    suspend fun loadWidgets(): List<DesktopWidget> = withContext(Dispatchers.IO) {
        val raw = readFileOrNull("widgets.json") ?: return@withContext defaultWidgets()
        runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                DesktopWidget(
                    id = o.getString("id"),
                    type = WidgetType.valueOf(o.getString("type")),
                    workspaceIndex = o.optInt("workspaceIndex", 0),
                    xDp = o.optDouble("xDp", 14.0).toFloat(),
                    yDp = o.optDouble("yDp", 14.0).toFloat(),
                    widthDp = o.optDouble("widthDp", 300.0).toFloat(),
                    heightDp = o.optDouble("heightDp", 132.0).toFloat(),
                    alpha = o.optDouble("alpha", 0.86).toFloat(),
                    compactMode = o.optBoolean("compactMode", false),
                    customTitle = o.optString("customTitle", ""),
                    configValue = o.optString("configValue", "")
                )
            }
        }.getOrElse { defaultWidgets() }
    }

    fun defaultWidgets(): List<DesktopWidget> = listOf(
        DesktopWidget(
            id = "w_clock_0",
            type = WidgetType.DIGITAL_CLOCK,
            workspaceIndex = 0,
            xDp = 14f,
            yDp = 12f,
            widthDp = 320f,
            heightDp = 112f
        ),
        DesktopWidget(
            id = "w_mem_0",
            type = WidgetType.MEMORY_MONITOR,
            workspaceIndex = 0,
            xDp = 14f,
            yDp = 136f,
            widthDp = 320f,
            heightDp = 98f
        ),
        DesktopWidget(
            id = "w_sys_1",
            type = WidgetType.SYSTEM_INFO,
            workspaceIndex = 1,
            xDp = 14f,
            yDp = 14f,
            widthDp = 320f,
            heightDp = 122f
        )
    )

    // --- Window Positions ---
    suspend fun saveWindowBounds(boundsMap: Map<String, WindowBounds>) = withContext(Dispatchers.IO) {
        val obj = JSONObject()
        boundsMap.forEach { (k, v) ->
            obj.put(
                k,
                JSONObject().apply {
                    put("xDp", v.xDp.toDouble())
                    put("yDp", v.yDp.toDouble())
                    put("widthDp", v.widthDp.toDouble())
                    put("heightDp", v.heightDp.toDouble())
                }
            )
        }
        writeJsonAtomic("window_bounds.json", obj.toString())
    }

    suspend fun loadWindowBounds(): Map<String, WindowBounds> = withContext(Dispatchers.IO) {
        val raw = readFileOrNull("window_bounds.json") ?: return@withContext emptyMap()
        runCatching {
            val obj = JSONObject(raw)
            val result = mutableMapOf<String, WindowBounds>()
            obj.keys().forEach { k ->
                val v = obj.getJSONObject(k)
                result[k] = WindowBounds(
                    xDp = v.getDouble("xDp").toFloat(),
                    yDp = v.getDouble("yDp").toFloat(),
                    widthDp = v.getDouble("widthDp").toFloat(),
                    heightDp = v.getDouble("heightDp").toFloat()
                )
            }
            result
        }.getOrDefault(emptyMap())
    }

    // --- Notes ---
    suspend fun saveNotes(notes: List<NoteDocument>) = withContext(Dispatchers.IO) {
        val arr = JSONArray()
        notes.forEach { n ->
            arr.put(
                JSONObject().apply {
                    put("id", n.id)
                    put("title", n.title)
                    put("content", n.content)
                    put("updatedAtMillis", n.updatedAtMillis)
                    put("isPinned", n.isPinned)
                }
            )
        }
        writeJsonAtomic("notes.json", arr.toString())
    }

    suspend fun loadNotes(): List<NoteDocument> = withContext(Dispatchers.IO) {
        val raw = readFileOrNull("notes.json") ?: return@withContext defaultNotes()
        runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                NoteDocument(
                    id = o.getString("id"),
                    title = o.getString("title"),
                    content = o.getString("content"),
                    updatedAtMillis = o.optLong("updatedAtMillis", System.currentTimeMillis()),
                    isPinned = o.optBoolean("isPinned", false)
                )
            }
        }.getOrElse { defaultNotes() }
    }

    private fun defaultNotes(): List<NoteDocument> = listOf(
        NoteDocument(
            id = "note_welcome",
            title = "NEXUS Quick Guide.md",
            content = "# Welcome to NEXUS Linux Desktop\n\n" +
                "- **Drag** window title bars to move windows\n" +
                "- **Double-tap** title bar to maximize/restore\n" +
                "- **Drag** the bottom-right corner handle to resize\n" +
                "- **Snap** windows by dragging to the left, right, or top edges\n\n" +
                "All notes autosave locally and can be exported anytime.",
            updatedAtMillis = System.currentTimeMillis(),
            isPinned = true
        )
    )

    // --- Calendar Events ---
    suspend fun saveCalendarEvents(events: List<CalendarEvent>) = withContext(Dispatchers.IO) {
        val arr = JSONArray()
        events.forEach { e ->
            arr.put(
                JSONObject().apply {
                    put("id", e.id)
                    put("title", e.title)
                    put("dateIso", e.dateIso)
                    put("timeText", e.timeText)
                    put("notes", e.notes)
                    put("hasReminder", e.hasReminder)
                }
            )
        }
        writeJsonAtomic("calendar_events.json", arr.toString())
    }

    suspend fun loadCalendarEvents(): List<CalendarEvent> = withContext(Dispatchers.IO) {
        val raw = readFileOrNull("calendar_events.json") ?: return@withContext emptyList()
        runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                CalendarEvent(
                    id = o.getString("id"),
                    title = o.getString("title"),
                    dateIso = o.getString("dateIso"),
                    timeText = o.optString("timeText", "09:00"),
                    notes = o.optString("notes", ""),
                    hasReminder = o.optBoolean("hasReminder", false)
                )
            }
        }.getOrDefault(emptyList())
    }

    // --- Terminal History ---
    suspend fun saveTerminalHistory(history: List<String>) = withContext(Dispatchers.IO) {
        val arr = JSONArray()
        history.takeLast(200).forEach { arr.put(it) }
        writeJsonAtomic("terminal_history.json", arr.toString())
    }

    suspend fun loadTerminalHistory(): List<String> = withContext(Dispatchers.IO) {
        val raw = readFileOrNull("terminal_history.json") ?: return@withContext emptyList()
        runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { arr.getString(it) }
        }.getOrDefault(emptyList())
    }

    // --- Favorites & Recents & Custom App Icons ---
    suspend fun saveAppPreferences(
        favorites: Set<String>,
        recents: List<String>,
        customIconMap: Map<String, String>
    ) = withContext(Dispatchers.IO) {
        val obj = JSONObject().apply {
            put("favorites", JSONArray(favorites.toList()))
            put("recents", JSONArray(recents))
            put("customIcons", JSONObject(customIconMap))
        }
        writeJsonAtomic("app_prefs.json", obj.toString())
    }

    suspend fun loadAppPreferences(): Triple<Set<String>, List<String>, Map<String, String>> =
        withContext(Dispatchers.IO) {
            val raw = readFileOrNull("app_prefs.json")
                ?: return@withContext Triple(
                    setOf(BuiltinAppId.TERMINAL.id, BuiltinAppId.CODE_STUDIO.id),
                    emptyList(),
                    emptyMap()
                )
            runCatching {
                val obj = JSONObject(raw)
                val favArr = obj.optJSONArray("favorites") ?: JSONArray()
                val recArr = obj.optJSONArray("recents") ?: JSONArray()
                val iconObj = obj.optJSONObject("customIcons") ?: JSONObject()
                val favs = (0 until favArr.length()).map { favArr.getString(it) }.toSet()
                val recs = (0 until recArr.length()).map { recArr.getString(it) }
                val icons = mutableMapOf<String, String>()
                iconObj.keys().forEach { k -> icons[k] = iconObj.getString(k) }
                Triple(favs, recs, icons)
            }.getOrDefault(Triple(emptySet(), emptyList(), emptyMap()))
        }

    // --- Safe Image Import (Icon / Wallpaper) with Downsampling for 3GB RAM ---
    suspend fun importImageToInternalStorage(
        uri: Uri,
        isWallpaper: Boolean
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val maxDim = if (isWallpaper) 1600 else 256
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, boundsOpts)
            }
            require(boundsOpts.outWidth > 0 && boundsOpts.outHeight > 0) {
                "Unsupported or unreadable image file."
            }
            var inSampleSize = 1
            while (boundsOpts.outWidth / inSampleSize > maxDim || boundsOpts.outHeight / inSampleSize > maxDim) {
                inSampleSize *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply { this.inSampleSize = inSampleSize }
            val bitmap = context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, decodeOpts)
            } ?: error("Failed to decode image.")

            val targetDir = if (isWallpaper) wallpapersDir else iconsDir
            val outFile = File(targetDir, "${if (isWallpaper) "wall" else "icon"}_${UUID.randomUUID()}.png")
            FileOutputStream(outFile).use { fos ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 92, fos)
            }
            bitmap.recycle()
            "file://${outFile.absolutePath}"
        }
    }

    // --- Full Backup Export / Import ---
    suspend fun exportBackupJson(): String = withContext(Dispatchers.IO) {
        val root = JSONObject()
        root.put("schemaVersion", CURRENT_SCHEMA_VERSION)
        root.put("exportedAtMillis", System.currentTimeMillis())
        root.put("activeTheme", themeToJson(loadActiveTheme()))
        val customThemesArr = JSONArray()
        loadCustomThemes().forEach { customThemesArr.put(themeToJson(it)) }
        root.put("customThemes", customThemesArr)
        root.put("settings", settingsToJson(loadSettings()))
        root.put("shortcuts", JSONArray(readFileOrNull("shortcuts.json") ?: "[]"))
        root.put("dockPins", JSONArray(readFileOrNull("dock_pins.json") ?: "[]"))
        root.put("widgets", JSONArray(readFileOrNull("widgets.json") ?: "[]"))
        root.put("notes", JSONArray(readFileOrNull("notes.json") ?: "[]"))
        root.put("calendarEvents", JSONArray(readFileOrNull("calendar_events.json") ?: "[]"))
        root.put("windowBounds", JSONObject(readFileOrNull("window_bounds.json") ?: "{}"))
        root.toString(2)
    }

    suspend fun importBackupJson(rawJson: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val root = JSONObject(rawJson)
            val version = root.optInt("schemaVersion", -1)
            require(version in 1..CURRENT_SCHEMA_VERSION) {
                "Invalid or unsupported NEXUS backup schema version."
            }
            root.optJSONObject("activeTheme")?.let { writeJsonAtomic("active_theme.json", it.toString()) }
            root.optJSONArray("customThemes")?.let { writeJsonAtomic("saved_themes.json", it.toString()) }
            root.optJSONObject("settings")?.let { writeJsonAtomic("desktop_settings.json", it.toString()) }
            root.optJSONArray("shortcuts")?.let { writeJsonAtomic("shortcuts.json", it.toString()) }
            root.optJSONArray("dockPins")?.let { writeJsonAtomic("dock_pins.json", it.toString()) }
            root.optJSONArray("widgets")?.let { writeJsonAtomic("widgets.json", it.toString()) }
            root.optJSONArray("notes")?.let { writeJsonAtomic("notes.json", it.toString()) }
            root.optJSONArray("calendarEvents")?.let { writeJsonAtomic("calendar_events.json", it.toString()) }
            root.optJSONObject("windowBounds")?.let { writeJsonAtomic("window_bounds.json", it.toString()) }
            Unit
        }
    }

    suspend fun resetAllToDefaults() = withContext(Dispatchers.IO) {
        dataDir.listFiles()?.forEach { it.delete() }
        saveActiveTheme(ThemePresets.NexusMidnight)
        saveSettings(DesktopSettings())
        saveShortcuts(defaultShortcuts())
        saveWidgets(defaultWidgets())
        saveNotes(defaultNotes())
    }

    fun calculateStorageUsageBytes(): Long {
        fun dirSize(dir: File): Long =
            dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
        return dirSize(dataDir) + dirSize(homeDir) + dirSize(iconsDir) + dirSize(wallpapersDir)
    }

    // --- JSON Serializers ---
    private fun themeToJson(t: DesktopThemeConfig): JSONObject = JSONObject().apply {
        put("id", t.id)
        put("name", t.name)
        put("accentColorHex", t.accentColorHex)
        put("surfaceColorHex", t.surfaceColorHex)
        put("backgroundColorHex", t.backgroundColorHex)
        put("windowAlpha", t.windowAlpha.toDouble())
        put("windowBorderWidthDp", t.windowBorderWidthDp.toDouble())
        put("windowCornerRadiusDp", t.windowCornerRadiusDp.toDouble())
        put("dockAlpha", t.dockAlpha.toDouble())
        put("dockPosition", t.dockPosition.name)
        put("fontPreset", t.fontPreset)
        put("wallpaperId", t.wallpaperId)
        put("iconSizeDp", t.iconSizeDp)
        put("showIconLabels", t.showIconLabels)
        put("gridColumns", t.gridColumns)
    }

    private fun jsonToTheme(o: JSONObject): DesktopThemeConfig = DesktopThemeConfig(
        id = o.optString("id", "nexus_midnight"),
        name = o.optString("name", "NEXUS Midnight"),
        accentColorHex = o.optLong("accentColorHex", 0xFF3B82F6L),
        surfaceColorHex = o.optLong("surfaceColorHex", 0xFF10192DL),
        backgroundColorHex = o.optLong("backgroundColorHex", 0xFF050811L),
        windowAlpha = o.optDouble("windowAlpha", 0.94).toFloat().coerceIn(0.55f, 1f),
        windowBorderWidthDp = o.optDouble("windowBorderWidthDp", 1.2).toFloat().coerceIn(0f, 3f),
        windowCornerRadiusDp = o.optDouble("windowCornerRadiusDp", 14.0).toFloat().coerceIn(0f, 24f),
        dockAlpha = o.optDouble("dockAlpha", 0.88).toFloat().coerceIn(0.4f, 1f),
        dockPosition = runCatching { DockPosition.valueOf(o.optString("dockPosition", "BOTTOM")) }
            .getOrDefault(DockPosition.BOTTOM),
        fontPreset = o.optString("fontPreset", "Space Grotesk"),
        wallpaperId = o.optString("wallpaperId", "builtin:nexus_wave"),
        iconSizeDp = o.optInt("iconSizeDp", 52).coerceIn(36, 72),
        showIconLabels = o.optBoolean("showIconLabels", true),
        gridColumns = o.optInt("gridColumns", 4).coerceIn(3, 6)
    )

    private fun settingsToJson(s: DesktopSettings): JSONObject = JSONObject().apply {
        put("animationPreset", s.animationPreset.name)
        put("workspaceCount", s.workspaceCount)
        put("activeWorkspace", s.activeWorkspace)
        put("rememberWindowPositions", s.rememberWindowPositions)
        put("lowRamPerformanceMode", s.lowRamPerformanceMode)
        put("showSecondsInStatusBar", s.showSecondsInStatusBar)
        put("showStatusBarRam", s.showStatusBarRam)
        put("confirmDestructiveActions", s.confirmDestructiveActions)
        put("showHiddenFiles", s.showHiddenFiles)
        put("enableDesktopNotifications", s.enableDesktopNotifications)
        put("lockDesktopLayout", s.lockDesktopLayout)
        put("terminalSettings", JSONObject().apply {
            put("fontSizeSp", s.terminalSettings.fontSizeSp)
            put("themeName", s.terminalSettings.themeName)
            put("maxHistoryLines", s.terminalSettings.maxHistoryLines)
            put("externalTerminalPackage", s.terminalSettings.externalTerminalPackage)
        })
        put("codeStudioSettings", JSONObject().apply {
            put("fontSizeSp", s.codeStudioSettings.fontSizeSp)
            put("themeName", s.codeStudioSettings.themeName)
            put("autoIndent", s.codeStudioSettings.autoIndent)
            put("showLineNumbers", s.codeStudioSettings.showLineNumbers)
            put("tabSize", s.codeStudioSettings.tabSize)
            put("remoteRunnerUrl", s.codeStudioSettings.remoteRunnerUrl)
        })
    }

    private fun jsonToSettings(o: JSONObject): DesktopSettings {
        val term = o.optJSONObject("terminalSettings")
        val code = o.optJSONObject("codeStudioSettings")
        return DesktopSettings(
            animationPreset = runCatching { AnimationPreset.valueOf(o.optString("animationPreset", "NORMAL")) }
                .getOrDefault(AnimationPreset.NORMAL),
            workspaceCount = o.optInt("workspaceCount", 3).coerceIn(1, 6),
            activeWorkspace = o.optInt("activeWorkspace", 0).coerceAtLeast(0),
            rememberWindowPositions = o.optBoolean("rememberWindowPositions", true),
            lowRamPerformanceMode = o.optBoolean("lowRamPerformanceMode", false),
            showSecondsInStatusBar = o.optBoolean("showSecondsInStatusBar", false),
            showStatusBarRam = o.optBoolean("showStatusBarRam", true),
            confirmDestructiveActions = o.optBoolean("confirmDestructiveActions", true),
            showHiddenFiles = o.optBoolean("showHiddenFiles", false),
            enableDesktopNotifications = o.optBoolean("enableDesktopNotifications", true),
            lockDesktopLayout = o.optBoolean("lockDesktopLayout", false),
            terminalSettings = TerminalSettings(
                fontSizeSp = term?.optInt("fontSizeSp", 13)?.coerceIn(10, 22) ?: 13,
                themeName = term?.optString("themeName", "Nexus Navy") ?: "Nexus Navy",
                maxHistoryLines = term?.optInt("maxHistoryLines", 250) ?: 250,
                externalTerminalPackage = term?.optString("externalTerminalPackage", "com.termux") ?: "com.termux"
            ),
            codeStudioSettings = CodeStudioSettings(
                fontSizeSp = code?.optInt("fontSizeSp", 13)?.coerceIn(10, 22) ?: 13,
                themeName = code?.optString("themeName", "Nexus Dark") ?: "Nexus Dark",
                autoIndent = code?.optBoolean("autoIndent", true) ?: true,
                showLineNumbers = code?.optBoolean("showLineNumbers", true) ?: true,
                tabSize = code?.optInt("tabSize", 4)?.coerceIn(2, 8) ?: 4,
                remoteRunnerUrl = code?.optString("remoteRunnerUrl", "") ?: ""
            )
        )
    }
}
