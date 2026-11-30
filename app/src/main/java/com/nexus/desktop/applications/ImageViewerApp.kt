package com.nexus.desktop.applications

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.RotateRight
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material.icons.rounded.ZoomOut
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import java.io.File

@Composable
fun ImageViewerApp(
    homeDir: File,
    wallpapersDir: File,
    initialUri: String? = null,
    onSetWallpaperUri: (String) -> Unit,
    onImportImageUri: suspend (android.net.Uri) -> String?,
    onShowToast: (String) -> Unit
) {
    val context = LocalContext.current
    val builtinGallery = remember {
        listOf(
            "builtin:nexus_wave" to "NEXUS Wave",
            "builtin:obsidian_grid" to "Obsidian Grid"
        )
    }

    val localFiles = remember(homeDir, wallpapersDir) {
        val pics = File(homeDir, "Pictures").listFiles()?.filter {
            it.isFile && it.extension.lowercase() in listOf("png", "jpg", "jpeg", "webp")
        }.orEmpty()
        val walls = wallpapersDir.listFiles()?.filter { it.isFile }.orEmpty()
        (pics + walls).map { "file://${it.absolutePath}" to it.name }
    }

    var selectedSource by remember(initialUri) {
        mutableStateOf(initialUri ?: localFiles.firstOrNull()?.first ?: "builtin:nexus_wave")
    }
    var zoomScale by remember { mutableFloatStateOf(1f) }
    var rotationDeg by remember { mutableFloatStateOf(0f) }
    var isFullscreen by remember { mutableStateOf(false) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            selectedSource = uri.toString()
            zoomScale = 1f
            rotationDeg = 0f
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Controls
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = {
                    photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                modifier = Modifier.size(34.dp)
            ) {
                Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = "Pick Photo", tint = MaterialTheme.colorScheme.primary)
            }
            IconButton(onClick = { zoomScale = (zoomScale - 0.35f).coerceAtLeast(0.5f) }, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Rounded.ZoomOut, contentDescription = "Zoom out")
            }
            IconButton(onClick = { zoomScale = (zoomScale + 0.35f).coerceAtMost(4f) }, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Rounded.ZoomIn, contentDescription = "Zoom in")
            }
            IconButton(onClick = { rotationDeg = (rotationDeg + 90f) % 360f }, modifier = Modifier.size(34.dp)) {
                Icon(Icons.AutoMirrored.Rounded.RotateRight, contentDescription = "Rotate 90°")
            }
            IconButton(onClick = { isFullscreen = true }, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Rounded.Fullscreen, contentDescription = "Fullscreen")
            }
            Spacer(Modifier.weight(1f))
            Button(
                onClick = {
                    onSetWallpaperUri(selectedSource)
                    onShowToast("NEXUS Wallpaper updated")
                }
            ) {
                Icon(Icons.Rounded.Wallpaper, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Wallpaper", fontSize = 11.sp)
            }
        }

        // Main Image Canvas
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(Color.Black)
                .pointerInput(Unit) {
                    detectTransformGestures { _, _, zoom, rotation ->
                        zoomScale = (zoomScale * zoom).coerceIn(0.5f, 4f)
                        rotationDeg = (rotationDeg + rotation) % 360f
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            ViewerImageSurface(
                source = selectedSource,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer(
                        scaleX = zoomScale,
                        scaleY = zoomScale,
                        rotationZ = rotationDeg
                    )
            )
        }

        // Thumbnail Strip
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
                .padding(8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(builtinGallery + localFiles) { (src, label) ->
                val selected = src == selectedSource
                Surface(
                    color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.25f) else MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                            selectedSource = src
                            zoomScale = 1f
                            rotationDeg = 0f
                        }
                ) {
                    Text(
                        text = label,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
        }
    }

    if (isFullscreen) {
        Dialog(
            onDismissRequest = { isFullscreen = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black),
                contentAlignment = Alignment.Center
            ) {
                ViewerImageSurface(
                    source = selectedSource,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer(scaleX = zoomScale, scaleY = zoomScale, rotationZ = rotationDeg)
                )
                IconButton(
                    onClick = { isFullscreen = false },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(16.dp)
                        .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                ) {
                    Icon(Icons.Rounded.FullscreenExit, contentDescription = "Exit Fullscreen", tint = Color.White)
                }
            }
        }
    }
}

@Composable
private fun ViewerImageSurface(source: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    when (source) {
        "builtin:nexus_wave" -> Image(
            painter = painterResource(R.drawable.img_wallpaper_nexus_wave),
            contentDescription = "NEXUS Wave",
            contentScale = ContentScale.Fit,
            modifier = modifier
        )
        "builtin:obsidian_grid" -> Image(
            painter = painterResource(R.drawable.img_wallpaper_obsidian_grid),
            contentDescription = "Obsidian Grid",
            contentScale = ContentScale.Fit,
            modifier = modifier
        )
        else -> AsyncImage(
            model = ImageRequest.Builder(context)
                .data(source)
                .size(1600)
                .build(),
            contentDescription = "Image preview",
            contentScale = ContentScale.Fit,
            modifier = modifier
        )
    }
}
