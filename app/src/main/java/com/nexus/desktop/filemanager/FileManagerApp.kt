package com.nexus.desktop.filemanager

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.provider.DocumentsContract
import com.nexus.desktop.common.BuiltinAppId
import com.nexus.desktop.common.ConfirmActionDialog
import com.nexus.desktop.common.formatBytesHuman
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class FileClipboard(val sourceFile: File, val isMove: Boolean)

@Composable
fun FileManagerApp(
    homeDir: File,
    showHiddenFiles: Boolean,
    confirmDestructive: Boolean,
    onOpenInBuiltinApp: (BuiltinAppId, String?) -> Unit,
    onShowToast: (String) -> Unit
) {
    val context = LocalContext.current
    var currentDir by remember { mutableStateOf(homeDir) }
    var refreshTick by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }
    var clipboard by remember { mutableStateOf<FileClipboard?>(null) }

    var safTreeUri by remember { mutableStateOf<android.net.Uri?>(null) }
    var safTreeFiles by remember { mutableStateOf<List<SafEntry>>(emptyList()) }

    var showNewFolderDialog by remember { mutableStateOf(false) }
    var folderNameDraft by remember { mutableStateOf("") }
    var fileToRename by remember { mutableStateOf<File?>(null) }
    var renameDraft by remember { mutableStateOf("") }
    var fileToDelete by remember { mutableStateOf<File?>(null) }
    var fileInfoTarget by remember { mutableStateOf<File?>(null) }
    var fileToExport by remember { mutableStateOf<File?>(null) }

    val safFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            }
            safTreeUri = uri
            safTreeFiles = SafHelper.listTreeChildren(context, uri)
        }
    }

    val importDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                val name = SafHelper.getDisplayName(context, uri) ?: "imported_${System.currentTimeMillis()}"
                val outFile = File(currentDir, name)
                context.contentResolver.openInputStream(uri)?.use { input ->
                    outFile.outputStream().use { output -> input.copyTo(output) }
                }
                refreshTick++
                onShowToast("Imported $name")
            }.onFailure { onShowToast("Import error: ${it.message}") }
        }
    }

    val exportDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*")
    ) { uri ->
        val src = fileToExport
        if (uri != null && src != null && src.isFile) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    src.inputStream().use { inp -> inp.copyTo(out) }
                }
                onShowToast("Exported ${src.name}")
            }.onFailure { onShowToast("Export error: ${it.message}") }
        }
        fileToExport = null
    }

    val entries = remember(currentDir, refreshTick, searchQuery, showHiddenFiles) {
        currentDir.listFiles()
            ?.filter { showHiddenFiles || !it.name.startsWith(".") }
            ?.filter { searchQuery.isBlank() || it.name.contains(searchQuery, ignoreCase = true) }
            ?.sortedWith(compareBy<File>({ !it.isDirectory }, { it.name.lowercase() }))
            .orEmpty()
    }

    fun openLocalFile(f: File) {
        val ext = f.extension.lowercase()
        when {
            ext in listOf("png", "jpg", "jpeg", "webp") ->
                onOpenInBuiltinApp(BuiltinAppId.IMAGE_VIEWER, "file://${f.absolutePath}")
            ext in listOf("mp3", "wav", "ogg", "m4a", "flac") ->
                onOpenInBuiltinApp(BuiltinAppId.MUSIC_PLAYER, "file://${f.absolutePath}")
            ext in listOf("py", "js", "ts", "kt", "java", "c", "cpp", "rs", "go", "html", "css", "json", "xml", "yaml", "yml", "sh", "sql", "dart", "lua", "rb", "php", "swift", "cs", "ps1", "asm") ->
                onOpenInBuiltinApp(BuiltinAppId.CODE_STUDIO, f.absolutePath)
            else ->
                onOpenInBuiltinApp(BuiltinAppId.CODE_STUDIO, f.absolutePath)
        }
    }

    Column(modifier = Modifier.fillMaxSize().padding(8.dp)) {
        // Toolbar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = {
                    if (safTreeUri != null) {
                        safTreeUri = null
                    } else if (currentDir.canonicalPath != homeDir.canonicalPath) {
                        currentDir = currentDir.parentFile ?: homeDir
                    }
                },
                modifier = Modifier.size(34.dp)
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Up")
            }
            Text(
                text = if (safTreeUri != null) "Android SAF Folder"
                else "~/" + currentDir.relativeTo(homeDir).path,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = { showNewFolderDialog = true }, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Rounded.CreateNewFolder, contentDescription = "New Folder")
            }
            IconButton(onClick = { importDocumentLauncher.launch(arrayOf("*/*")) }, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Rounded.UploadFile, contentDescription = "Import File")
            }
            IconButton(onClick = { safFolderLauncher.launch(null) }, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Rounded.FolderOpen, contentDescription = "Browse Android Folder (SAF)", tint = MaterialTheme.colorScheme.secondary)
            }
            if (clipboard != null && safTreeUri == null) {
                IconButton(
                    onClick = {
                        val cb = clipboard!!
                        val dst = File(currentDir, cb.sourceFile.name)
                        runCatching {
                            if (cb.isMove) {
                                cb.sourceFile.renameTo(dst)
                            } else {
                                if (cb.sourceFile.isDirectory) cb.sourceFile.copyRecursively(dst, overwrite = true)
                                else cb.sourceFile.copyTo(dst, overwrite = true)
                            }
                            clipboard = null
                            refreshTick++
                            onShowToast("Pasted ${dst.name}")
                        }.onFailure { onShowToast("Paste failed: ${it.message}") }
                    },
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(Icons.Rounded.ContentPaste, contentDescription = "Paste", tint = MaterialTheme.colorScheme.primary)
                }
            }
        }

        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Search files...") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp)
        )

        if (safTreeUri != null) {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                items(safTreeFiles) { doc ->
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                if (doc.isDirectory) {
                                    val tree = safTreeUri
                                    if (tree != null) {
                                        val docId = DocumentsContract.getDocumentId(doc.uri)
                                        safTreeFiles = SafHelper.listTreeChildren(context, tree, docId)
                                    }
                                } else {
                                    val intent = Intent(Intent.ACTION_VIEW).apply {
                                        setDataAndType(doc.uri, doc.mimeType)
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                                    }
                                    runCatching { context.startActivity(intent) }
                                        .onFailure { onShowToast("No app available to open ${doc.name}") }
                                }
                            }
                    ) {
                        Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                if (doc.isDirectory) Icons.Rounded.Folder else Icons.Rounded.Description,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(doc.name, fontWeight = FontWeight.Medium)
                                Text(
                                    if (doc.isDirectory) "Directory" else formatBytesHuman(doc.sizeBytes),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                items(entries, key = { it.absolutePath }) { file ->
                    val icon = when {
                        file.isDirectory -> Icons.Rounded.Folder
                        file.extension.lowercase() in listOf("png", "jpg", "jpeg", "webp") -> Icons.Rounded.Image
                        file.extension.lowercase() in listOf("mp3", "wav", "ogg", "m4a") -> Icons.Rounded.MusicNote
                        file.extension.lowercase() in listOf("py", "kt", "js", "ts", "java", "c", "cpp", "rs", "go") -> Icons.Rounded.Code
                        else -> Icons.Rounded.Description
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
                            .clickable {
                                if (file.isDirectory) currentDir = file else openLocalFile(file)
                            }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            icon,
                            contentDescription = null,
                            tint = if (file.isDirectory) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(file.name, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                if (file.isDirectory) "${file.listFiles()?.size ?: 0} items" else formatBytesHuman(file.length()),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (file.isFile) {
                            IconButton(onClick = {
                                fileToExport = file
                                exportDocumentLauncher.launch(file.name)
                            }, modifier = Modifier.size(30.dp)) {
                                Icon(Icons.Rounded.Download, contentDescription = "Export", modifier = Modifier.size(16.dp))
                            }
                        }
                        IconButton(onClick = { clipboard = FileClipboard(file, false); onShowToast("Copied ${file.name}") }, modifier = Modifier.size(30.dp)) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy", modifier = Modifier.size(16.dp))
                        }
                        IconButton(onClick = { clipboard = FileClipboard(file, true); onShowToast("Cut ${file.name}") }, modifier = Modifier.size(30.dp)) {
                            Icon(Icons.Rounded.ContentCut, contentDescription = "Move", modifier = Modifier.size(16.dp))
                        }
                        IconButton(onClick = { renameDraft = file.name; fileToRename = file }, modifier = Modifier.size(30.dp)) {
                            Icon(Icons.Rounded.DriveFileRenameOutline, contentDescription = "Rename", modifier = Modifier.size(16.dp))
                        }
                        IconButton(onClick = { fileInfoTarget = file }, modifier = Modifier.size(30.dp)) {
                            Icon(Icons.Rounded.Info, contentDescription = "Info", modifier = Modifier.size(16.dp))
                        }
                        IconButton(onClick = {
                            if (confirmDestructive) fileToDelete = file
                            else {
                                file.deleteRecursively()
                                refreshTick++
                            }
                        }, modifier = Modifier.size(30.dp)) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }
    }

    if (showNewFolderDialog) {
        AlertDialog(
            onDismissRequest = { showNewFolderDialog = false },
            title = { Text("Create Folder") },
            text = {
                OutlinedTextField(value = folderNameDraft, onValueChange = { folderNameDraft = it }, label = { Text("Folder name") }, singleLine = true)
            },
            confirmButton = {
                Button(onClick = {
                    val clean = folderNameDraft.trim()
                    if (clean.isNotBlank()) {
                        File(currentDir, clean).mkdirs()
                        refreshTick++
                    }
                    folderNameDraft = ""
                    showNewFolderDialog = false
                }) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { showNewFolderDialog = false }) { Text("Cancel") } }
        )
    }

    fileToRename?.let { target ->
        AlertDialog(
            onDismissRequest = { fileToRename = null },
            title = { Text("Rename") },
            text = { OutlinedTextField(value = renameDraft, onValueChange = { renameDraft = it }, singleLine = true) },
            confirmButton = {
                Button(onClick = {
                    val clean = renameDraft.trim()
                    if (clean.isNotBlank()) {
                        target.renameTo(File(target.parentFile, clean))
                        refreshTick++
                    }
                    fileToRename = null
                }) { Text("Rename") }
            },
            dismissButton = { TextButton(onClick = { fileToRename = null }) { Text("Cancel") } }
        )
    }

    fileToDelete?.let { target ->
        ConfirmActionDialog(
            title = "Delete '${target.name}'?",
            message = "This will permanently remove ${target.name} from NEXUS workspace.",
            confirmLabel = "Delete",
            onConfirm = {
                target.deleteRecursively()
                refreshTick++
                fileToDelete = null
            },
            onDismiss = { fileToDelete = null }
        )
    }

    fileInfoTarget?.let { target ->
        val dt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date(target.lastModified()))
        AlertDialog(
            onDismissRequest = { fileInfoTarget = null },
            title = { Text("File Properties") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Name: ${target.name}")
                    Text("Type: ${if (target.isDirectory) "Directory" else target.extension.uppercase().ifBlank { "File" }}")
                    Text("Size: ${formatBytesHuman(target.length())}")
                    Text("Modified: $dt")
                    Text("Path: ~/${target.relativeTo(homeDir).path}")
                }
            },
            confirmButton = { TextButton(onClick = { fileInfoTarget = null }) { Text("Close") } }
        )
    }
}
