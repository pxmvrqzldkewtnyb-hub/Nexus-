package com.nexus.desktop.codestudio

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.FindReplace
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.JetBrainsMonoFamily
import com.nexus.desktop.common.CodeStudioSettings
import com.nexus.desktop.filemanager.SafHelper
import com.nexus.desktop.terminal.NexusShellInterpreter
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

data class EditorTab(
    val id: String = UUID.randomUUID().toString(),
    val file: File,
    val content: String,
    val isDirty: Boolean = false,
    val language: CodeLanguage = CodeLanguage.fromFileName(file.name),
    val undoStack: List<String> = emptyList(),
    val redoStack: List<String> = emptyList()
)

@Composable
fun CodeStudioApp(
    homeDir: File,
    settings: CodeStudioSettings,
    initialFilePath: String? = null,
    onUpdateSettings: (CodeStudioSettings) -> Unit,
    onShowToast: (String) -> Unit
) {
    val context = LocalContext.current
    val projectsRoot = remember(homeDir) { File(homeDir, "Projects").apply { mkdirs() } }
    val themePalette = remember(settings.themeName) {
        EditorThemes.find { it.name == settings.themeName } ?: EditorThemes.first()
    }

    val tabs = remember { mutableStateListOf<EditorTab>() }
    var activeTabIndex by remember { mutableIntStateOf(0) }
    var showExplorer by remember { mutableStateOf(false) }
    var showSearchReplace by remember { mutableStateOf(false) }
    var showCapabilitiesDialog by remember { mutableStateOf(false) }
    var showLanguageMenu by remember { mutableStateOf(false) }
    var showNewFileDialog by remember { mutableStateOf(false) }
    var newFileName by remember { mutableStateOf("script.py") }
    var searchText by remember { mutableStateOf("") }
    var replaceText by remember { mutableStateOf("") }
    var consoleOutput by remember { mutableStateOf<String?>(null) }
    var foldOutlineOnly by remember { mutableStateOf(false) }
    var explorerRefresh by remember { mutableIntStateOf(0) }

    fun openFileInTab(file: File) {
        val existingIdx = tabs.indexOfFirst { it.file.absolutePath == file.absolutePath }
        if (existingIdx >= 0) {
            activeTabIndex = existingIdx
            return
        }
        val text = runCatching { if (file.exists()) file.readText() else "" }.getOrDefault("")
        tabs.add(EditorTab(file = file, content = text))
        activeTabIndex = tabs.lastIndex
    }

    LaunchedEffect(Unit) {
        if (tabs.isEmpty()) {
            val defaultFile = initialFilePath?.let { File(it) }?.takeIf { it.exists() }
                ?: File(projectsRoot, "hello_nexus/main.py").takeIf { it.exists() }
                ?: File(projectsRoot, "hello_nexus/scratch.kt").apply {
                    parentFile?.mkdirs()
                    if (!exists()) writeText("fun main() {\n    println(\"NEXUS Code Studio\")\n}\n")
                }
            openFileInTab(defaultFile)
        }
    }

    LaunchedEffect(initialFilePath) {
        if (!initialFilePath.isNullOrBlank()) {
            val f = File(initialFilePath)
            if (f.exists() && f.isFile) openFileInTab(f)
        }
    }

    val importFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                val name = SafHelper.getDisplayName(context, uri) ?: "imported_${System.currentTimeMillis()}.txt"
                val content = context.contentResolver.openInputStream(uri)?.bufferedReader()?.readText().orEmpty()
                val target = File(projectsRoot, "hello_nexus/$name").apply { parentFile?.mkdirs() }
                target.writeText(content)
                openFileInTab(target)
                explorerRefresh++
            }.onFailure { onShowToast("Import failed: ${it.message}") }
        }
    }

    val safeIndex = activeTabIndex.coerceIn(0, (tabs.size - 1).coerceAtLeast(0))
    val activeTab = tabs.getOrNull(safeIndex)

    fun updateActiveContent(newText: String) {
        val tab = tabs.getOrNull(safeIndex) ?: return
        if (newText == tab.content) return
        // Basic automatic indentation when a newline is added
        val finalContent = if (
            settings.autoIndent &&
            newText.length == tab.content.length + 1 &&
            newText.endsWith("\n") &&
            tab.content.isNotEmpty()
        ) {
            val prevLine = tab.content.substringAfterLast('\n')
            val indent = prevLine.takeWhile { it == ' ' || it == '\t' }
            val extra = if (prevLine.trimEnd().endsWith("{") || prevLine.trimEnd().endsWith(":")) " ".repeat(settings.tabSize) else ""
            newText + indent + extra
        } else newText

        tabs[safeIndex] = tab.copy(
            content = finalContent,
            isDirty = true,
            undoStack = (tab.undoStack + tab.content).takeLast(40),
            redoStack = emptyList()
        )
    }

    fun saveActiveTab() {
        val tab = tabs.getOrNull(safeIndex) ?: return
        runCatching {
            tab.file.parentFile?.mkdirs()
            tab.file.writeText(tab.content)
            tabs[safeIndex] = tab.copy(isDirty = false)
            onShowToast("Saved ${tab.file.name}")
        }.onFailure { onShowToast("Save failed: ${it.message}") }
    }

    fun runLocalSandbox() {
        val tab = activeTab ?: return
        consoleOutput = when (tab.language) {
            CodeLanguage.JSON -> runCatching {
                val trimmed = tab.content.trim()
                if (trimmed.startsWith("[")) JSONArray(trimmed).toString(2)
                else JSONObject(trimmed).toString(2)
                "Valid JSON (${tab.content.lines().size} lines)"
            }.getOrElse { "JSON Parse Error: ${it.message}" }

            CodeLanguage.XML, CodeLanguage.HTML -> {
                val openTags = Regex("<([A-Za-z0-9_-]+)[^/>]*>").findAll(tab.content).count()
                val closeTags = Regex("</([A-Za-z0-9_-]+)>").findAll(tab.content).count()
                "Markup Check (${tab.language.displayName}): $openTags opening tags, $closeTags closing tags."
            }

            CodeLanguage.MARKDOWN -> {
                val headings = tab.content.lines().filter { it.trimStart().startsWith("#") }
                if (headings.isEmpty()) "Markdown valid (no headings)"
                else "Markdown Outline:\n" + headings.joinToString("\n")
            }

            CodeLanguage.BASH -> {
                val interp = NexusShellInterpreter(homeDir, { com.nexus.desktop.common.DesktopSettings() }, { _, _ -> "" }, {}, { emptyList() })
                val out = tab.content.lines()
                    .map { it.trim() }
                    .filter { it.isNotEmpty() && !it.startsWith("#") }
                    .mapNotNull { cmd -> interp.execute(cmd, homeDir, emptyList()).output.takeIf { it.isNotBlank() } }
                if (out.isEmpty()) "Bash sandbox finished (0 output lines)." else out.joinToString("\n")
            }

            else -> "${tab.language.displayName}: ${tab.language.executionNote}"
        }
    }

    val bracketStatus = remember(activeTab?.content) {
        val txt = activeTab?.content.orEmpty()
        var p = 0
        var b = 0
        var c = 0
        txt.forEach {
            when (it) {
                '(' -> p++
                ')' -> p--
                '[' -> b++
                ']' -> b--
                '{' -> c++
                '}' -> c--
            }
        }
        if (p == 0 && b == 0 && c == 0) "Brackets OK" else "Unmatched: ()=$p []=$b {}=$c"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(themePalette.background)
    ) {
        // Top Action Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(themePalette.gutterBg)
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { showExplorer = !showExplorer }, modifier = Modifier.size(30.dp)) {
                Icon(Icons.Rounded.Folder, contentDescription = "Project Files", tint = themePalette.type, modifier = Modifier.size(16.dp))
            }
            IconButton(onClick = { showNewFileDialog = true }, modifier = Modifier.size(30.dp)) {
                Icon(Icons.Rounded.Add, contentDescription = "New File", tint = themePalette.text, modifier = Modifier.size(16.dp))
            }
            IconButton(onClick = { saveActiveTab() }, modifier = Modifier.size(30.dp).testTag("codestudio_save")) {
                Icon(Icons.Rounded.Save, contentDescription = "Save File", tint = themePalette.keyword, modifier = Modifier.size(16.dp))
            }
            IconButton(onClick = { importFileLauncher.launch(arrayOf("*/*")) }, modifier = Modifier.size(30.dp)) {
                Icon(Icons.Rounded.UploadFile, contentDescription = "Import", tint = themePalette.text, modifier = Modifier.size(16.dp))
            }
            IconButton(
                onClick = {
                    val tab = tabs.getOrNull(safeIndex) ?: return@IconButton
                    val prev = tab.undoStack.lastOrNull() ?: return@IconButton
                    tabs[safeIndex] = tab.copy(
                        content = prev,
                        isDirty = true,
                        undoStack = tab.undoStack.dropLast(1),
                        redoStack = (tab.redoStack + tab.content).takeLast(40)
                    )
                },
                modifier = Modifier.size(30.dp)
            ) {
                Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = "Undo", tint = themePalette.text, modifier = Modifier.size(16.dp))
            }
            IconButton(
                onClick = {
                    val tab = tabs.getOrNull(safeIndex) ?: return@IconButton
                    val next = tab.redoStack.lastOrNull() ?: return@IconButton
                    tabs[safeIndex] = tab.copy(
                        content = next,
                        isDirty = true,
                        undoStack = (tab.undoStack + tab.content).takeLast(40),
                        redoStack = tab.redoStack.dropLast(1)
                    )
                },
                modifier = Modifier.size(30.dp)
            ) {
                Icon(Icons.AutoMirrored.Rounded.Redo, contentDescription = "Redo", tint = themePalette.text, modifier = Modifier.size(16.dp))
            }
            IconButton(onClick = { showSearchReplace = !showSearchReplace }, modifier = Modifier.size(30.dp)) {
                Icon(Icons.Rounded.FindReplace, contentDescription = "Search & Replace", tint = themePalette.text, modifier = Modifier.size(16.dp))
            }
            IconButton(
                onClick = {
                    val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cb.setPrimaryClip(ClipData.newPlainText("Code", activeTab?.content.orEmpty()))
                    onShowToast("Code copied")
                },
                modifier = Modifier.size(30.dp)
            ) {
                Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy all", tint = themePalette.text, modifier = Modifier.size(15.dp))
            }
            IconButton(
                onClick = {
                    val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    val clip = cb.primaryClip?.getItemAt(0)?.text?.toString().orEmpty()
                    if (clip.isNotEmpty() && activeTab != null) {
                        updateActiveContent(activeTab.content + clip)
                    }
                },
                modifier = Modifier.size(30.dp)
            ) {
                Icon(Icons.Rounded.ContentPaste, contentDescription = "Paste", tint = themePalette.text, modifier = Modifier.size(15.dp))
            }
            Spacer(Modifier.weight(1f))
            IconButton(onClick = { showCapabilitiesDialog = true }, modifier = Modifier.size(30.dp)) {
                Icon(Icons.Rounded.Info, contentDescription = "Language Capabilities", tint = themePalette.string, modifier = Modifier.size(16.dp))
            }
            IconButton(onClick = { runLocalSandbox() }, modifier = Modifier.size(30.dp)) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = "Run / Validate", tint = themePalette.string, modifier = Modifier.size(18.dp))
            }
        }

        // Open Tabs Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .background(Color.Black.copy(alpha = 0.25f))
                .padding(horizontal = 6.dp, vertical = 3.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            tabs.forEachIndexed { idx, tab ->
                val selected = idx == safeIndex
                Surface(
                    color = if (selected) themePalette.keyword.copy(alpha = 0.22f) else Color.Transparent,
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier.clickable { activeTabIndex = idx }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${tab.file.name}${if (tab.isDirty) "*" else ""}",
                            color = if (selected) themePalette.text else themePalette.comment,
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 11.sp
                        )
                        if (tabs.size > 1) {
                            Spacer(Modifier.width(4.dp))
                            Icon(
                                Icons.Rounded.Close,
                                contentDescription = "Close tab",
                                tint = themePalette.comment,
                                modifier = Modifier
                                    .size(13.dp)
                                    .clickable {
                                        tabs.removeAt(idx)
                                        if (activeTabIndex >= tabs.size) activeTabIndex = tabs.lastIndex
                                    }
                            )
                        }
                    }
                }
            }
        }

        // Optional Search & Replace Bar
        if (showSearchReplace && activeTab != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(themePalette.gutterBg)
                    .padding(6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = searchText,
                    onValueChange = { searchText = it },
                    placeholder = { Text("Find", fontSize = 11.sp) },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = replaceText,
                    onValueChange = { replaceText = it },
                    placeholder = { Text("Replace", fontSize = 11.sp) },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Button(onClick = {
                    if (searchText.isNotEmpty()) {
                        updateActiveContent(activeTab.content.replace(searchText, replaceText))
                    }
                }) {
                    Text("All", fontSize = 11.sp)
                }
            }
        }

        // Main Workspace: Explorer Sidebar + Editor
        Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (showExplorer) {
                val allProjectFiles = remember(projectsRoot, explorerRefresh) {
                    projectsRoot.walkTopDown()
                        .filter { it.isFile }
                        .sortedBy { it.relativeTo(projectsRoot).path }
                        .toList()
                }
                LazyColumn(
                    modifier = Modifier
                        .width(136.dp)
                        .fillMaxHeight()
                        .background(themePalette.gutterBg)
                        .padding(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    item {
                        Text("PROJECTS", fontSize = 10.sp, color = themePalette.comment, fontWeight = FontWeight.Bold)
                    }
                    items(allProjectFiles) { f ->
                        Text(
                            text = f.relativeTo(projectsRoot).path,
                            color = if (f.absolutePath == activeTab?.file?.absolutePath) themePalette.keyword else themePalette.text,
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(4.dp))
                                .clickable { openFileInTab(f) }
                                .padding(4.dp)
                        )
                    }
                }
            }

            if (activeTab != null) {
                val scrollState = rememberScrollState()
                val hScroll = rememberScrollState()
                val lines = remember(activeTab.content) { activeTab.content.lines() }
                val visualTransformation = remember(activeTab.language, themePalette) {
                    SyntaxHighlightVisualTransformation(activeTab.language, themePalette)
                }

                if (foldOutlineOnly) {
                    // Folded Symbol / Block Outline View
                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        items(lines.mapIndexed { idx, l -> idx + 1 to l }.filter { (_, l) ->
                            val t = l.trimStart()
                            t.startsWith("fun ") || t.startsWith("def ") || t.startsWith("class ") ||
                                t.startsWith("function ") || t.startsWith("fn ") || t.startsWith("func ") ||
                                t.startsWith("#") || t.endsWith("{")
                        }) { (lineNum, lineText) ->
                            Text(
                                text = "${lineNum.toString().padStart(4)}: ${lineText.trim()}",
                                color = themePalette.keyword,
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = settings.fontSizeSp.sp
                            )
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .verticalScroll(scrollState)
                    ) {
                        if (settings.showLineNumbers) {
                            Column(
                                modifier = Modifier
                                    .background(themePalette.gutterBg)
                                    .padding(horizontal = 6.dp, vertical = 8.dp),
                                horizontalAlignment = Alignment.End
                            ) {
                                lines.indices.forEach { i ->
                                    Text(
                                        text = (i + 1).toString(),
                                        color = themePalette.comment,
                                        fontFamily = JetBrainsMonoFamily,
                                        fontSize = settings.fontSizeSp.sp,
                                        lineHeight = (settings.fontSizeSp + 6).sp
                                    )
                                }
                            }
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .horizontalScroll(hScroll)
                                .padding(8.dp)
                        ) {
                            BasicTextField(
                                value = activeTab.content,
                                onValueChange = { updateActiveContent(it) },
                                visualTransformation = visualTransformation,
                                textStyle = TextStyle(
                                    color = themePalette.text,
                                    fontFamily = JetBrainsMonoFamily,
                                    fontSize = settings.fontSizeSp.sp,
                                    lineHeight = (settings.fontSizeSp + 6).sp
                                ),
                                cursorBrush = SolidColor(themePalette.keyword),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("codestudio_editor")
                            )
                        }
                    }
                }
            }
        }

        // Optional Output Console
        consoleOutput?.let { out ->
            Surface(
                color = Color.Black.copy(alpha = 0.7f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = out,
                        color = themePalette.string,
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 11.sp,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { consoleOutput = null }, modifier = Modifier.size(24.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "Dismiss output", tint = themePalette.comment, modifier = Modifier.size(14.dp))
                    }
                }
            }
        }

        // Bottom Status Bar (Language Mode, Fold toggle, Bracket check, Font size)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(themePalette.gutterBg)
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box {
                Text(
                    text = activeTab?.language?.displayName ?: "Plain Text",
                    color = themePalette.keyword,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clickable { showLanguageMenu = true }
                )
                DropdownMenu(
                    expanded = showLanguageMenu,
                    onDismissRequest = { showLanguageMenu = false }
                ) {
                    CodeLanguage.entries.forEach { lang ->
                        DropdownMenuItem(
                            text = { Text("${lang.displayName} (.${lang.extensions.firstOrNull() ?: "txt"})") },
                            onClick = {
                                tabs.getOrNull(safeIndex)?.let { tabs[safeIndex] = it.copy(language = lang) }
                                showLanguageMenu = false
                            }
                        )
                    }
                }
            }

            Text(
                text = if (foldOutlineOnly) "Fold: Outline" else "Fold: Code",
                color = themePalette.type,
                fontSize = 11.sp,
                modifier = Modifier.clickable { foldOutlineOnly = !foldOutlineOnly }
            )
            Text(
                text = bracketStatus,
                color = themePalette.comment,
                fontSize = 10.sp,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${settings.fontSizeSp}sp",
                color = themePalette.text,
                fontSize = 11.sp,
                modifier = Modifier.clickable {
                    val next = if (settings.fontSizeSp >= 18) 11 else settings.fontSizeSp + 1
                    onUpdateSettings(settings.copy(fontSizeSp = next))
                }
            )
        }
    }

    if (showNewFileDialog) {
        AlertDialog(
            onDismissRequest = { showNewFileDialog = false },
            title = { Text("New Code File") },
            text = {
                OutlinedTextField(
                    value = newFileName,
                    onValueChange = { newFileName = it },
                    label = { Text("Filename (e.g. main.rs, app.kt, index.html)") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    val clean = newFileName.trim().ifBlank { "untitled.txt" }
                    val target = File(projectsRoot, "hello_nexus/$clean").apply {
                        parentFile?.mkdirs()
                        if (!exists()) writeText("")
                    }
                    openFileInTab(target)
                    explorerRefresh++
                    showNewFileDialog = false
                }) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { showNewFileDialog = false }) { Text("Cancel") } }
        )
    }

    if (showCapabilitiesDialog) {
        val lang = activeTab?.language ?: CodeLanguage.PLAIN_TEXT
        AlertDialog(
            onDismissRequest = { showCapabilitiesDialog = false },
            title = { Text("${lang.displayName} Capabilities") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("1. Syntax Highlighting: Supported (${CodeLanguage.entries.size} languages)")
                    Text("2. Code Editing & Formatting: Supported (Line numbers, Auto-indent, Undo/Redo, Find/Replace, Fold Outline)")
                    Text("3. Code Execution: ${if (lang.supportsLocalSandboxEval) "Local Sandbox Validation/Preview" else "Not bundled locally (optional Remote Runner in Settings)"}")
                    Text("4. Compilation: ${if (lang.supportsLocalCompile) "Supported" else "Not bundled locally (requires external toolchain)"}")
                    Spacer(Modifier.height(4.dp))
                    Text(lang.executionNote, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            confirmButton = { TextButton(onClick = { showCapabilitiesDialog = false }) { Text("OK") } }
        )
    }
}
