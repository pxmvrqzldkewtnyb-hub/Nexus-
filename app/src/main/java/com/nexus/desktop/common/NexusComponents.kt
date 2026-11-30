package com.nexus.desktop.common

import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.MonitorHeart
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

fun BuiltinAppId.iconVector(): ImageVector = when (this) {
    BuiltinAppId.TERMINAL -> Icons.Rounded.Terminal
    BuiltinAppId.NOTES -> Icons.Rounded.Description
    BuiltinAppId.SYSTEM_MONITOR -> Icons.Rounded.MonitorHeart
    BuiltinAppId.CLOCK -> Icons.Rounded.Schedule
    BuiltinAppId.FILE_MANAGER -> Icons.Rounded.Folder
    BuiltinAppId.CODE_STUDIO -> Icons.Rounded.Code
    BuiltinAppId.CALCULATOR -> Icons.Rounded.Calculate
    BuiltinAppId.CALENDAR -> Icons.Rounded.CalendarMonth
    BuiltinAppId.MUSIC_PLAYER -> Icons.Rounded.MusicNote
    BuiltinAppId.IMAGE_VIEWER -> Icons.Rounded.Image
    BuiltinAppId.SETTINGS -> Icons.Rounded.Settings
}

fun BuiltinAppId.badgeColors(): Pair<Color, Color> = when (this) {
    BuiltinAppId.TERMINAL -> Color(0xFF0F172A) to Color(0xFF38BDF8)
    BuiltinAppId.NOTES -> Color(0xFF1E293B) to Color(0xFF60A5FA)
    BuiltinAppId.SYSTEM_MONITOR -> Color(0xFF064E3B) to Color(0xFF34D399)
    BuiltinAppId.CLOCK -> Color(0xFF1E1B4B) to Color(0xFF818CF8)
    BuiltinAppId.FILE_MANAGER -> Color(0xFF172554) to Color(0xFF3B82F6)
    BuiltinAppId.CODE_STUDIO -> Color(0xFF0C1424) to Color(0xFF06B6D4)
    BuiltinAppId.CALCULATOR -> Color(0xFF312E81) to Color(0xFFA5B4FC)
    BuiltinAppId.CALENDAR -> Color(0xFF1E293B) to Color(0xFFF59E0B)
    BuiltinAppId.MUSIC_PLAYER -> Color(0xFF3B0764) to Color(0xFFE879F9)
    BuiltinAppId.IMAGE_VIEWER -> Color(0xFF0F3E4A) to Color(0xFF2DD4BF)
    BuiltinAppId.SETTINGS -> Color(0xFF1E293B) to Color(0xFF94A3B8)
}

@Composable
fun NexusAppIcon(
    builtinAppId: BuiltinAppId? = null,
    androidPackageName: String? = null,
    customIconUri: String? = null,
    size: Dp = 48.dp,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val shape = RoundedCornerShape(14.dp)

    if (!customIconUri.isNullOrBlank()) {
        AsyncImage(
            model = ImageRequest.Builder(context)
                .data(customIconUri)
                .crossfade(false)
                .size(160)
                .build(),
            contentDescription = builtinAppId?.defaultTitle ?: androidPackageName ?: "App icon",
            contentScale = ContentScale.Crop,
            modifier = modifier
                .size(size)
                .clip(shape)
                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f), shape)
        )
        return
    }

    if (builtinAppId != null) {
        val (bg, fg) = builtinAppId.badgeColors()
        Box(
            modifier = modifier
                .size(size)
                .clip(shape)
                .background(
                    Brush.linearGradient(
                        listOf(bg, bg.copy(alpha = 0.85f), MaterialTheme.colorScheme.primary.copy(alpha = 0.25f))
                    )
                )
                .border(1.dp, fg.copy(alpha = 0.35f), shape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = builtinAppId.iconVector(),
                contentDescription = builtinAppId.defaultTitle,
                tint = fg,
                modifier = Modifier.size(size * 0.56f)
            )
        }
        return
    }

    if (androidPackageName != null) {
        val iconBitmap = produceState<ImageBitmap?>(initialValue = null, key1 = androidPackageName) {
            value = withContext(Dispatchers.IO) {
                runCatching {
                    val drawable = context.packageManager.getApplicationIcon(androidPackageName)
                    drawableToBitmap(drawable, 128).asImageBitmap()
                }.getOrNull()
            }
        }.value

        if (iconBitmap != null) {
            Image(
                bitmap = iconBitmap,
                contentDescription = androidPackageName,
                contentScale = ContentScale.Fit,
                modifier = modifier
                    .size(size)
                    .clip(shape)
            )
            return
        }
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.Apps,
            contentDescription = "App",
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(size * 0.56f)
        )
    }
}

private fun drawableToBitmap(drawable: Drawable, maxSizePx: Int): Bitmap {
    if (drawable is BitmapDrawable && drawable.bitmap != null) {
        return drawable.bitmap
    }
    val w = drawable.intrinsicWidth.takeIf { it > 0 }?.coerceAtMost(maxSizePx) ?: maxSizePx
    val h = drawable.intrinsicHeight.takeIf { it > 0 }?.coerceAtMost(maxSizePx) ?: maxSizePx
    val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    drawable.setBounds(0, 0, canvas.width, canvas.height)
    drawable.draw(canvas)
    return bitmap
}

@Composable
fun ConfirmActionDialog(
    title: String,
    message: String,
    confirmLabel: String = "Confirm",
    isDestructive: Boolean = true,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontWeight = FontWeight.SemiBold) },
        text = { Text(message, style = MaterialTheme.typography.bodyMedium) },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = if (isDestructive) {
                    ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                } else {
                    ButtonDefaults.buttonColors()
                }
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun SectionHeaderCard(
    title: String,
    subtitle: String? = null,
    trailing: @Composable (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.SemiBold
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (trailing != null) {
            Spacer(Modifier.width(8.dp))
            trailing()
        }
    }
}

fun formatBytesHuman(bytes: Long): String {
    if (bytes < 1024) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024) return String.format("%.1f KB", kb)
    val mb = kb / 1024.0
    if (mb < 1024) return String.format("%.1f MB", mb)
    val gb = mb / 1024.0
    return String.format("%.2f GB", gb)
}
