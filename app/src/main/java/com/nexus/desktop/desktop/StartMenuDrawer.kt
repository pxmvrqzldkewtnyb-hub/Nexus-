package com.nexus.desktop.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexus.desktop.applications.AppCatalog
import com.nexus.desktop.common.AppCategory
import com.nexus.desktop.common.BuiltinAppId
import com.nexus.desktop.common.InstalledAppInfo
import com.nexus.desktop.common.NexusAppIcon

enum class StartMenuFilter(val label: String) {
    ALL("All"),
    BUILTIN("Built-in"),
    ANDROID("Android"),
    FAVORITES("Favorites"),
    RECENT("Recent")
}

private data class UnifiedAppEntry(
    val key: String,
    val label: String,
    val category: AppCategory,
    val builtinAppId: BuiltinAppId? = null,
    val androidPackageName: String? = null
)

@Composable
fun StartMenuDrawer(
    installedApps: List<InstalledAppInfo>,
    favoriteIds: Set<String>,
    recentIds: List<String>,
    dockPins: List<String>,
    customIconMap: Map<String, String>,
    onLaunchBuiltin: (BuiltinAppId) -> Unit,
    onLaunchAndroid: (String) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onPinToDesktop: (label: String, builtin: BuiltinAppId?, pkg: String?) -> Unit,
    onToggleDockPin: (String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(StartMenuFilter.ALL) }
    var selectedCategory by remember { mutableStateOf<AppCategory?>(null) }

    val unifiedList = remember(installedApps) {
        val builtins = BuiltinAppId.entries.map {
            UnifiedAppEntry(it.id, it.defaultTitle, it.category, builtinAppId = it)
        }
        val androids = installedApps.map {
            UnifiedAppEntry(it.packageName, it.label, it.category, androidPackageName = it.packageName)
        }
        builtins + androids
    }

    val filtered = remember(unifiedList, query, filter, selectedCategory, favoriteIds, recentIds) {
        val base = when (filter) {
            StartMenuFilter.ALL -> unifiedList
            StartMenuFilter.BUILTIN -> unifiedList.filter { it.builtinAppId != null }
            StartMenuFilter.ANDROID -> unifiedList.filter { it.androidPackageName != null }
            StartMenuFilter.FAVORITES -> unifiedList.filter { it.key in favoriteIds }
            StartMenuFilter.RECENT -> recentIds.mapNotNull { id -> unifiedList.find { it.key == id } }
        }
        base.filter { entry ->
            (selectedCategory == null || entry.category == selectedCategory) &&
                (query.isBlank() || entry.label.contains(query, ignoreCase = true))
        }
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .testTag("start_menu_drawer"),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.97f),
        tonalElevation = 10.dp,
        shadowElevation = 18.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f), RoundedCornerShape(18.dp))
                .padding(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "NEXUS Applications",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onClose, modifier = Modifier.testTag("close_start_menu")) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close Start Menu")
                }
            }

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search apps & tools...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("start_menu_search")
            )

            Spacer(Modifier.height(8.dp))

            // Mode Tabs
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                StartMenuFilter.entries.forEach { f ->
                    FilterChip(
                        selected = filter == f,
                        onClick = { filter = f },
                        label = { Text(f.label, fontSize = 11.sp) }
                    )
                }
            }

            // Category Strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(
                    selected = selectedCategory == null,
                    onClick = { selectedCategory = null },
                    label = { Text("All Categories", fontSize = 10.sp) }
                )
                AppCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = if (selectedCategory == cat) null else cat },
                        label = { Text(cat.label, fontSize = 10.sp) }
                    )
                }
            }

            Spacer(Modifier.height(6.dp))

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 310.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                if (filtered.isEmpty()) {
                    item {
                        Box(
                            modifier = Modifier.fillMaxWidth().padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("No matching applications", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                } else {
                    items(filtered, key = { it.key }) { app ->
                        var menuOpen by remember { mutableStateOf(false) }
                        val isFav = app.key in favoriteIds
                        val isDocked = app.key in dockPins
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                                .clickable {
                                    if (app.builtinAppId != null) onLaunchBuiltin(app.builtinAppId)
                                    else if (app.androidPackageName != null) onLaunchAndroid(app.androidPackageName)
                                }
                                .padding(horizontal = 10.dp, vertical = 7.dp)
                                .testTag("app_menu_item_${app.key}"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            NexusAppIcon(
                                builtinAppId = app.builtinAppId,
                                androidPackageName = app.androidPackageName,
                                customIconUri = customIconMap[app.key],
                                size = 36.dp
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(app.label, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    text = if (app.builtinAppId != null) "NEXUS • ${app.category.label}" else "Android • ${app.category.label}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { onToggleFavorite(app.key) }, modifier = Modifier.size(34.dp)) {
                                Icon(
                                    if (isFav) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                    contentDescription = "Favorite",
                                    tint = if (isFav) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Box {
                                IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(34.dp)) {
                                    Icon(Icons.Rounded.MoreVert, contentDescription = "More actions", modifier = Modifier.size(18.dp))
                                }
                                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                    DropdownMenuItem(
                                        text = { Text("Pin to Desktop") },
                                        leadingIcon = { Icon(Icons.Rounded.PushPin, contentDescription = null) },
                                        onClick = {
                                            onPinToDesktop(app.label, app.builtinAppId, app.androidPackageName)
                                            menuOpen = false
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text(if (isDocked) "Remove from Dock" else "Pin to Dock") },
                                        onClick = {
                                            onToggleDockPin(app.key)
                                            menuOpen = false
                                        }
                                    )
                                    if (app.androidPackageName != null) {
                                        DropdownMenuItem(
                                            text = { Text("App Info") },
                                            onClick = {
                                                AppCatalog.openAndroidAppInfo(context, app.androidPackageName)
                                                menuOpen = false
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            // Footer quick bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { onLaunchBuiltin(BuiltinAppId.TERMINAL) },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.Terminal, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Terminal", fontSize = 11.sp)
                }
                OutlinedButton(
                    onClick = { onLaunchBuiltin(BuiltinAppId.SETTINGS) },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Settings", fontSize = 11.sp)
                }
                OutlinedButton(
                    onClick = { AppCatalog.openDefaultLauncherSettings(context) },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Rounded.Home, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Home", fontSize = 11.sp)
                }
            }
        }
    }
}
