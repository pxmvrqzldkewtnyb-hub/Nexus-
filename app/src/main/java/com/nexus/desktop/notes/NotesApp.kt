package com.nexus.desktop.notes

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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.FormatBold
import androidx.compose.material.icons.rounded.FormatItalic
import androidx.compose.material.icons.rounded.FormatListBulleted
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Title
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.JetBrainsMonoFamily
import com.nexus.desktop.common.ConfirmActionDialog
import com.nexus.desktop.common.NoteDocument
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

@Composable
fun NotesApp(
    notes: List<NoteDocument>,
    onSaveNotes: (List<NoteDocument>) -> Unit,
    onShowToast: (String) -> Unit
) {
    val context = LocalContext.current
    var searchQuery by remember { mutableStateOf("") }
    var selectedNoteId by remember { mutableStateOf(notes.firstOrNull()?.id) }
    var showListSidebar by remember { mutableStateOf(false) }
    var previewMode by remember { mutableStateOf(false) }
    var noteToDelete by remember { mutableStateOf<NoteDocument?>(null) }
    var noteToRename by remember { mutableStateOf<NoteDocument?>(null) }
    var renameDraft by remember { mutableStateOf("") }

    val selectedNote = notes.find { it.id == selectedNoteId } ?: notes.firstOrNull()
    var titleDraft by remember(selectedNote?.id) { mutableStateOf(selectedNote?.title ?: "") }
    var contentDraft by remember(selectedNote?.id) { mutableStateOf(selectedNote?.content ?: "") }
    var lastSavedLabel by remember(selectedNote?.id) { mutableStateOf("Saved") }

    // Autosave debounce
    LaunchedEffect(selectedNote?.id, titleDraft, contentDraft) {
        if (selectedNote == null) return@LaunchedEffect
        if (titleDraft != selectedNote.title || contentDraft != selectedNote.content) {
            lastSavedLabel = "Saving..."
            delay(350)
            val updated = notes.map {
                if (it.id == selectedNote.id) {
                    it.copy(
                        title = titleDraft.ifBlank { "Untitled Note.md" },
                        content = contentDraft,
                        updatedAtMillis = System.currentTimeMillis()
                    )
                } else it
            }
            onSaveNotes(updated)
            lastSavedLabel = "Autosaved"
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/markdown")
    ) { uri ->
        if (uri != null && selectedNote != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use {
                    it.write(contentDraft.toByteArray())
                }
                onShowToast("Exported ${selectedNote.title}")
            }.onFailure { onShowToast("Export failed: ${it.message}") }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.readText().orEmpty()
                val newNote = NoteDocument(
                    id = "note_${UUID.randomUUID().toString().take(8)}",
                    title = "Imported_${SimpleDateFormat("HHmm", Locale.getDefault()).format(Date())}.md",
                    content = text,
                    updatedAtMillis = System.currentTimeMillis()
                )
                onSaveNotes(listOf(newNote) + notes)
                selectedNoteId = newNote.id
                onShowToast("Note imported")
            }.onFailure { onShowToast("Import failed: ${it.message}") }
        }
    }

    val filteredNotes = remember(notes, searchQuery) {
        if (searchQuery.isBlank()) notes
        else notes.filter {
            it.title.contains(searchQuery, ignoreCase = true) ||
                it.content.contains(searchQuery, ignoreCase = true)
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Top Toolbar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilterChip(
                selected = showListSidebar,
                onClick = { showListSidebar = !showListSidebar },
                label = { Text("Docs (${notes.size})", fontSize = 11.sp) }
            )
            Spacer(Modifier.width(6.dp))
            IconButton(
                onClick = {
                    val created = NoteDocument(
                        id = "note_${UUID.randomUUID().toString().take(8)}",
                        title = "Note ${notes.size + 1}.md",
                        content = "# New Note\n\n",
                        updatedAtMillis = System.currentTimeMillis()
                    )
                    onSaveNotes(listOf(created) + notes)
                    selectedNoteId = created.id
                    showListSidebar = false
                },
                modifier = Modifier
                    .size(34.dp)
                    .testTag("notes_new_button")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "New note", tint = MaterialTheme.colorScheme.primary)
            }
            IconButton(
                onClick = { importLauncher.launch(arrayOf("text/plain", "text/markdown", "*/*")) },
                modifier = Modifier.size(34.dp)
            ) {
                Icon(Icons.Rounded.UploadFile, contentDescription = "Import note")
            }
            if (selectedNote != null) {
                IconButton(
                    onClick = { exportLauncher.launch(selectedNote.title) },
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = "Export note")
                }
                IconButton(
                    onClick = {
                        renameDraft = selectedNote.title
                        noteToRename = selectedNote
                    },
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(Icons.Rounded.DriveFileRenameOutline, contentDescription = "Rename note")
                }
                IconButton(
                    onClick = { noteToDelete = selectedNote },
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(Icons.Rounded.Delete, contentDescription = "Delete note", tint = MaterialTheme.colorScheme.error)
                }
            }
            Spacer(Modifier.weight(1f))
            Text(
                text = lastSavedLabel,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary
            )
        }

        if (showListSidebar || selectedNote == null) {
            // Document List & Search
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(10.dp)
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search notes...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(filteredNotes, key = { it.id }) { doc ->
                        val active = doc.id == selectedNote?.id
                        val dateText = SimpleDateFormat("MMM dd, HH:mm", Locale.getDefault())
                            .format(Date(doc.updatedAtMillis))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (active) MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
                                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                                )
                                .border(
                                    1.dp,
                                    if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                                    RoundedCornerShape(10.dp)
                                )
                                .clickable {
                                    selectedNoteId = doc.id
                                    showListSidebar = false
                                }
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(doc.title, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    doc.content.lineSequence().firstOrNull { it.isNotBlank() } ?: "Empty document",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(dateText, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        } else {
            // Formatting Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FormatActionChip(Icons.Rounded.Title, "H1") { contentDraft += "\n# " }
                FormatActionChip(Icons.Rounded.FormatBold, "Bold") { contentDraft += "**bold**" }
                FormatActionChip(Icons.Rounded.FormatItalic, "Italic") { contentDraft += "*italic*" }
                FormatActionChip(Icons.Rounded.FormatListBulleted, "List") { contentDraft += "\n- " }
                FormatActionChip(Icons.Rounded.CheckBox, "Todo") { contentDraft += "\n- [ ] " }
                FormatActionChip(Icons.Rounded.Code, "Code") { contentDraft += "\n```\n\n```" }
                Spacer(Modifier.width(6.dp))
                FilterChip(
                    selected = previewMode,
                    onClick = { previewMode = !previewMode },
                    leadingIcon = { Icon(Icons.Rounded.Visibility, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text(if (previewMode) "Edit" else "Preview", fontSize = 11.sp) }
                )
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                BasicTextField(
                    value = titleDraft,
                    onValueChange = { titleDraft = it },
                    singleLine = true,
                    textStyle = MaterialTheme.typography.titleMedium.copy(
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                        .testTag("notes_title_input")
                )

                if (previewMode) {
                    val formatted = remember(contentDraft) { renderSimpleMarkdown(contentDraft) }
                    Text(
                        text = formatted,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.background.copy(alpha = 0.45f))
                            .padding(10.dp)
                    ) {
                        if (contentDraft.isEmpty()) {
                            Text(
                                "Start typing your note...",
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                            )
                        }
                        BasicTextField(
                            value = contentDraft,
                            onValueChange = { contentDraft = it },
                            textStyle = TextStyle(
                                color = MaterialTheme.colorScheme.onSurface,
                                fontSize = 14.sp,
                                lineHeight = 20.sp,
                                fontFamily = JetBrainsMonoFamily
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .testTag("notes_body_input")
                        )
                    }
                }
            }
        }
    }

    noteToDelete?.let { target ->
        ConfirmActionDialog(
            title = "Delete Note?",
            message = "Delete '${target.title}' permanently?",
            confirmLabel = "Delete",
            onConfirm = {
                val remaining = notes.filterNot { it.id == target.id }
                onSaveNotes(remaining)
                selectedNoteId = remaining.firstOrNull()?.id
                noteToDelete = null
            },
            onDismiss = { noteToDelete = null }
        )
    }

    noteToRename?.let { target ->
        AlertDialog(
            onDismissRequest = { noteToRename = null },
            title = { Text("Rename Note") },
            text = {
                OutlinedTextField(
                    value = renameDraft,
                    onValueChange = { renameDraft = it },
                    singleLine = true,
                    label = { Text("Title") }
                )
            },
            confirmButton = {
                Button(onClick = {
                    val clean = renameDraft.trim().ifBlank { target.title }
                    onSaveNotes(notes.map { if (it.id == target.id) it.copy(title = clean) else it })
                    titleDraft = clean
                    noteToRename = null
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { noteToRename = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun FormatActionChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = label, modifier = Modifier.size(15.dp))
            Spacer(Modifier.width(4.dp))
            Text(label, fontSize = 11.sp)
        }
    }
}

private fun renderSimpleMarkdown(source: String) = buildAnnotatedString {
    source.lines().forEachIndexed { index, raw ->
        val line = raw
        when {
            line.startsWith("# ") -> withStyle(SpanStyle(fontWeight = FontWeight.Bold, fontSize = 18.sp)) {
                append(line.removePrefix("# "))
            }
            line.startsWith("## ") -> withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, fontSize = 16.sp)) {
                append(line.removePrefix("## "))
            }
            line.startsWith("- [ ] ") -> append("☐ ${line.removePrefix("- [ ] ")}")
            line.startsWith("- [x] ") -> append("☑ ${line.removePrefix("- [x] ")}")
            line.startsWith("- ") -> append("• ${line.removePrefix("- ")}")
            else -> {
                var i = 0
                while (i < line.length) {
                    if (line.startsWith("**", i)) {
                        val end = line.indexOf("**", i + 2)
                        if (end > i + 2) {
                            withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                                append(line.substring(i + 2, end))
                            }
                            i = end + 2
                            continue
                        }
                    } else if (line[i] == '*' && (i == 0 || line[i - 1] != '*')) {
                        val end = line.indexOf('*', i + 1)
                        if (end > i + 1) {
                            withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                                append(line.substring(i + 1, end))
                            }
                            i = end + 1
                            continue
                        }
                    }
                    append(line[i])
                    i++
                }
            }
        }
        if (index < source.lines().lastIndex) append("\n")
    }
}
