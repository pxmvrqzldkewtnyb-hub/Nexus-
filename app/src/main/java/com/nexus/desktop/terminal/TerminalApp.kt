package com.nexus.desktop.terminal

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.JetBrainsMonoFamily
import com.nexus.desktop.common.BuiltinAppId
import com.nexus.desktop.common.DesktopSettings
import java.io.File
import java.util.UUID

data class TerminalThemeColors(
    val name: String,
    val bg: Color,
    val fg: Color,
    val prompt: Color,
    val accent: Color
)

val TerminalColorThemes = listOf(
    TerminalThemeColors("Nexus Navy", Color(0xFF060B16), Color(0xFFE2E8F0), Color(0xFF38BDF8), Color(0xFF3B82F6)),
    TerminalThemeColors("Matrix Green", Color(0xFF030A05), Color(0xFF86EFAC), Color(0xFF22C55E), Color(0xFF4ADE80)),
    TerminalThemeColors("Solarized Dark", Color(0xFF002B36), Color(0xFF93A1A1), Color(0xFF268BD2), Color(0xFF2AA198)),
    TerminalThemeColors("Amber CRT", Color(0xFF0E0902), Color(0xFFFDE68A), Color(0xFFF59E0B), Color(0xFFFBBF24)),
    TerminalThemeColors("Nord", Color(0xFF2E3440), Color(0xFFD8DEE9), Color(0xFF88C0D0), Color(0xFF81A1C1))
)

data class TerminalLine(
    val id: String = UUID.randomUUID().toString(),
    val text: String,
    val isCommand: Boolean = false
)

data class TerminalTabState(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val workingDir: File,
    val lines: List<TerminalLine>
)

@Composable
fun TerminalApp(
    homeDir: File,
    settings: DesktopSettings,
    initialHistory: List<String>,
    installedAppLabels: List<String>,
    onPersistHistory: (List<String>) -> Unit,
    onUpdateTerminalSettings: (fontSizeSp: Int?, themeName: String?) -> Unit,
    onLaunchBuiltinApp: (BuiltinAppId) -> Unit,
    onShowToast: (String) -> Unit
) {
    val context = LocalContext.current
    val themeColors = remember(settings.terminalSettings.themeName) {
        TerminalColorThemes.find { it.name == settings.terminalSettings.themeName }
            ?: TerminalColorThemes.first()
    }

    val tabs = remember {
        mutableStateListOf(
            TerminalTabState(
                title = "sh-1",
                workingDir = homeDir,
                lines = listOf(
                    TerminalLine(text = "NEXUS Safe User-Space Shell • Type 'help' for commands."),
                    TerminalLine(text = "Workspace: ~/nexus_home (non-root internal sandbox)")
                )
            )
        )
    }
    var activeTabIndex by remember { mutableIntStateOf(0) }
    var commandInput by remember { mutableStateOf("") }
    val history = remember { mutableStateListOf<String>().apply { addAll(initialHistory) } }
    var historyCursor by remember { mutableIntStateOf(-1) }

    val interpreter = remember(homeDir) {
        NexusShellInterpreter(
            homeDir = homeDir,
            getSettings = { settings },
            onUpdateTerminalSetting = { key, value ->
                when (key.lowercase()) {
                    "font" -> {
                        val sz = value.toIntOrNull()?.coerceIn(10, 22)
                        if (sz != null) {
                            onUpdateTerminalSettings(sz, null)
                            "Terminal font size updated to ${sz}sp"
                        } else "Invalid font size (use 10..22)"
                    }
                    "theme" -> {
                        val match = TerminalColorThemes.find { it.name.equals(value, true) }
                        if (match != null) {
                            onUpdateTerminalSettings(null, match.name)
                            "Terminal theme set to ${match.name}"
                        } else {
                            "Available themes: ${TerminalColorThemes.joinToString { it.name }}"
                        }
                    }
                    else -> "Unknown terminal setting '$key'"
                }
            },
            onLaunchBuiltinApp = onLaunchBuiltinApp,
            getInstalledAppLabels = { installedAppLabels }
        )
    }

    val safeIndex = activeTabIndex.coerceIn(0, (tabs.size - 1).coerceAtLeast(0))
    val activeTab = tabs[safeIndex]
    val listState = rememberLazyListState()

    val suggestions = remember(commandInput, activeTab.workingDir) {
        if (commandInput.isBlank()) emptyList()
        else interpreter.autocomplete(activeTab.workingDir, commandInput).take(6)
    }

    LaunchedEffect(activeTab.lines.size) {
        if (activeTab.lines.isNotEmpty()) {
            listState.animateScrollToItem(activeTab.lines.lastIndex)
        }
    }

    fun runCommand() {
        val raw = commandInput
        commandInput = ""
        historyCursor = -1
        val promptPath = interpreter.formatVirtualPath(activeTab.workingDir)
        val cmdLine = TerminalLine(text = "nexus:$promptPath$ $raw", isCommand = true)

        if (raw.isNotBlank()) {
            history.add(raw)
            if (history.size > settings.terminalSettings.maxHistoryLines) {
                history.removeAt(0)
            }
            onPersistHistory(history.toList())
        }

        val res = interpreter.execute(raw, activeTab.workingDir, history.toList())
        val updatedLines = if (res.clearScreen) {
            emptyList()
        } else {
            val outLines = if (res.output.isBlank()) emptyList()
            else res.output.split("\n").map { TerminalLine(text = it) }
            (activeTab.lines + cmdLine + outLines).takeLast(400)
        }
        tabs[safeIndex] = activeTab.copy(
            workingDir = res.newWorkingDir ?: activeTab.workingDir,
            lines = updatedLines
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(themeColors.bg)
    ) {
        // Tab bar + tools
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color.Black.copy(alpha = 0.35f))
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                tabs.forEachIndexed { idx, tab ->
                    val selected = idx == safeIndex
                    Surface(
                        color = if (selected) themeColors.accent.copy(alpha = 0.25f) else Color.Transparent,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.clickable { activeTabIndex = idx }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = tab.title,
                                color = if (selected) themeColors.prompt else themeColors.fg.copy(alpha = 0.7f),
                                fontFamily = JetBrainsMonoFamily,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium
                            )
                            if (tabs.size > 1) {
                                Spacer(Modifier.width(4.dp))
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Close tab",
                                    tint = themeColors.fg.copy(alpha = 0.6f),
                                    modifier = Modifier
                                        .size(14.dp)
                                        .clickable {
                                            tabs.removeAt(idx)
                                            if (activeTabIndex >= tabs.size) activeTabIndex = tabs.lastIndex
                                        }
                                )
                            }
                        }
                    }
                }
                IconButton(
                    onClick = {
                        tabs.add(
                            TerminalTabState(
                                title = "sh-${tabs.size + 1}",
                                workingDir = homeDir,
                                lines = listOf(TerminalLine(text = "New shell session started."))
                            )
                        )
                        activeTabIndex = tabs.lastIndex
                    },
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "New terminal tab", tint = themeColors.prompt, modifier = Modifier.size(16.dp))
                }
            }

            // Copy, Paste, Optional External Runtime
            IconButton(
                onClick = {
                    val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    val text = activeTab.lines.joinToString("\n") { it.text }
                    cb.setPrimaryClip(ClipData.newPlainText("NEXUS Terminal", text))
                    onShowToast("Terminal output copied")
                },
                modifier = Modifier.size(30.dp)
            ) {
                Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy output", tint = themeColors.fg, modifier = Modifier.size(15.dp))
            }
            IconButton(
                onClick = {
                    val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    val clip = cb.primaryClip?.getItemAt(0)?.text?.toString().orEmpty()
                    if (clip.isNotEmpty()) commandInput += clip
                },
                modifier = Modifier.size(30.dp)
            ) {
                Icon(Icons.Rounded.ContentPaste, contentDescription = "Paste", tint = themeColors.fg, modifier = Modifier.size(15.dp))
            }
            val extPkg = settings.terminalSettings.externalTerminalPackage
            val hasExt = remember(extPkg) {
                extPkg.isNotBlank() && context.packageManager.getLaunchIntentForPackage(extPkg) != null
            }
            if (hasExt) {
                IconButton(
                    onClick = {
                        context.packageManager.getLaunchIntentForPackage(extPkg)?.let {
                            it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            context.startActivity(it)
                        }
                    },
                    modifier = Modifier.size(30.dp)
                ) {
                    Icon(Icons.Rounded.OpenInNew, contentDescription = "Open external Linux runtime", tint = themeColors.prompt, modifier = Modifier.size(15.dp))
                }
            }
        }

        // Scrollable Output with Text Selection
        SelectionContainer(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                items(activeTab.lines, key = { it.id }) { line ->
                    Text(
                        text = line.text,
                        color = if (line.isCommand) themeColors.prompt else themeColors.fg,
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = settings.terminalSettings.fontSizeSp.sp,
                        lineHeight = (settings.terminalSettings.fontSizeSp + 5).sp
                    )
                }
            }
        }

        // Autocomplete Chips
        if (suggestions.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 8.dp, vertical = 3.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                suggestions.forEach { sugg ->
                    Surface(
                        color = themeColors.accent.copy(alpha = 0.2f),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier.clickable {
                            val parts = commandInput.split(" ")
                            commandInput = if (parts.size <= 1 && !commandInput.endsWith(" ")) {
                                "$sugg "
                            } else {
                                (parts.dropLast(1) + sugg).joinToString(" ")
                            }
                        }
                    ) {
                        Text(
                            text = sugg,
                            color = themeColors.prompt,
                            fontFamily = JetBrainsMonoFamily,
                            fontSize = 11.sp,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }

        // Command Input Prompt + History Navigation
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color.Black.copy(alpha = 0.45f))
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${interpreter.formatVirtualPath(activeTab.workingDir)}$",
                color = themeColors.prompt,
                fontFamily = JetBrainsMonoFamily,
                fontSize = settings.terminalSettings.fontSizeSp.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.width(6.dp))
            Box(modifier = Modifier.weight(1f)) {
                if (commandInput.isEmpty()) {
                    Text(
                        text = "type command...",
                        color = themeColors.fg.copy(alpha = 0.35f),
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = settings.terminalSettings.fontSizeSp.sp
                    )
                }
                BasicTextField(
                    value = commandInput,
                    onValueChange = { commandInput = it },
                    singleLine = true,
                    textStyle = TextStyle(
                        color = themeColors.fg,
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = settings.terminalSettings.fontSizeSp.sp
                    ),
                    cursorBrush = SolidColor(themeColors.prompt),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { runCommand() }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("terminal_input")
                )
            }
            IconButton(
                onClick = {
                    if (history.isNotEmpty()) {
                        historyCursor = if (historyCursor == -1) history.lastIndex else (historyCursor - 1).coerceAtLeast(0)
                        commandInput = history[historyCursor]
                    }
                },
                modifier = Modifier.size(30.dp)
            ) {
                Icon(Icons.Rounded.ArrowUpward, contentDescription = "Previous command", tint = themeColors.fg, modifier = Modifier.size(16.dp))
            }
            IconButton(
                onClick = {
                    if (history.isNotEmpty() && historyCursor != -1) {
                        if (historyCursor < history.lastIndex) {
                            historyCursor++
                            commandInput = history[historyCursor]
                        } else {
                            historyCursor = -1
                            commandInput = ""
                        }
                    }
                },
                modifier = Modifier.size(30.dp)
            ) {
                Icon(Icons.Rounded.ArrowDownward, contentDescription = "Next command", tint = themeColors.fg, modifier = Modifier.size(16.dp))
            }
            IconButton(
                onClick = { runCommand() },
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(themeColors.accent)
                    .testTag("terminal_run_button")
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = "Run command", tint = Color.White, modifier = Modifier.size(18.dp))
            }
        }
    }
}
