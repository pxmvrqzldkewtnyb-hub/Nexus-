package com.nexus.desktop.applications

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.theme.JetBrainsMonoFamily

@Composable
fun MusicPlayerApp(
    initialAudioUri: String? = null
) {
    val context = LocalContext.current
    val state by MusicPlayerCoordinator.state.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        MusicPlayerCoordinator.ensureDefaultTrack(context)
    }
    LaunchedEffect(initialAudioUri) {
        if (!initialAudioUri.isNullOrBlank()) {
            MusicPlayerCoordinator.addTrackFromUri(context, android.net.Uri.parse(initialAudioUri))
            val idx = MusicPlayerCoordinator.state.value.queue.lastIndex
            if (idx >= 0) {
                MusicPlayerCoordinator.sendCommand(context, MusicPlaybackService.ACTION_PLAY, index = idx)
            }
        }
    }

    val notifPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        MusicPlayerCoordinator.sendCommand(context, MusicPlaybackService.ACTION_TOGGLE)
    }

    val audioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        uris.forEach { uri ->
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            MusicPlayerCoordinator.addTrackFromUri(context, uri)
        }
        if (uris.isNotEmpty()) {
            val idx = MusicPlayerCoordinator.state.value.queue.lastIndex
            MusicPlayerCoordinator.sendCommand(context, MusicPlaybackService.ACTION_PLAY, index = idx)
        }
    }

    fun toggleWithNotifPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            MusicPlayerCoordinator.sendCommand(context, MusicPlaybackService.ACTION_TOGGLE)
        }
    }

    val current = state.currentTrack

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Now Playing Card
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            current?.title ?: "No Track Selected",
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            current?.artist ?: "Browse audio via Storage Access Framework",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Button(onClick = { audioPicker.launch(arrayOf("audio/*")) }) {
                        Icon(Icons.Rounded.AudioFile, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add", fontSize = 11.sp)
                    }
                }

                Spacer(Modifier.height(8.dp))

                // Seek bar
                val dur = state.durationMs.coerceAtLeast(1L)
                Slider(
                    value = (state.positionMs.toFloat() / dur.toFloat()).coerceIn(0f, 1f),
                    onValueChange = { frac ->
                        MusicPlayerCoordinator.sendCommand(
                            context,
                            MusicPlaybackService.ACTION_SEEK,
                            seekMs = (frac * dur).toLong()
                        )
                    }
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(formatMs(state.positionMs), fontFamily = JetBrainsMonoFamily, fontSize = 10.sp)
                    Text(formatMs(state.durationMs), fontFamily = JetBrainsMonoFamily, fontSize = 10.sp)
                }

                // Transport Controls
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = {
                        MusicPlayerCoordinator.sendCommand(context, MusicPlaybackService.ACTION_PREV)
                    }) {
                        Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous track")
                    }
                    Spacer(Modifier.width(12.dp))
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary)
                            .clickable { toggleWithNotifPermission() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (state.isPlaying) "Pause" else "Play",
                            tint = Color.White
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    IconButton(onClick = {
                        MusicPlayerCoordinator.sendCommand(context, MusicPlaybackService.ACTION_NEXT)
                    }) {
                        Icon(Icons.Rounded.SkipNext, contentDescription = "Next track")
                    }
                }

                // Volume
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.VolumeUp, contentDescription = "Volume", modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Slider(
                        value = state.volume,
                        onValueChange = { vol ->
                            MusicPlayerCoordinator.sendCommand(context, MusicPlaybackService.ACTION_VOLUME, volume = vol)
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        Text("Queue (${state.queue.size})", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)

        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            itemsIndexed(state.queue) { idx, track ->
                val active = idx == state.currentIndex
                Surface(
                    color = if (active) MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            MusicPlayerCoordinator.sendCommand(context, MusicPlaybackService.ACTION_PLAY, index = idx)
                        }
                ) {
                    Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(track.title, fontWeight = if (active) FontWeight.Bold else FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(track.artist, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (track.durationMs > 0) {
                            Text(formatMs(track.durationMs), fontFamily = JetBrainsMonoFamily, fontSize = 11.sp)
                        }
                    }
                }
            }
        }
    }
}

private fun formatMs(ms: Long): String {
    val sec = (ms / 1000).coerceAtLeast(0)
    return String.format("%02d:%02d", sec / 60, sec % 60)
}
