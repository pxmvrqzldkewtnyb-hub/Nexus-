package com.nexus.desktop.windowmanager

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CropSquare
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material.icons.rounded.FilterNone
import androidx.compose.material.icons.rounded.HorizontalRule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.nexus.desktop.animations.AnimationEngine
import com.nexus.desktop.common.AnimationPreset
import com.nexus.desktop.common.DesktopThemeConfig
import com.nexus.desktop.common.DesktopWindow
import com.nexus.desktop.common.iconVector
import kotlin.math.roundToInt

@Composable
fun FloatingWindowFrame(
    window: DesktopWindow,
    isFocused: Boolean,
    themeConfig: DesktopThemeConfig,
    animationPreset: AnimationPreset,
    onFocus: () -> Unit,
    onMinimize: () -> Unit,
    onToggleMaximize: () -> Unit,
    onClose: () -> Unit,
    onDragDelta: (dxDp: Float, dyDp: Float) -> Unit,
    onDragEnd: () -> Unit,
    onResizeDelta: (dwDp: Float, dhDp: Float) -> Unit,
    content: @Composable () -> Unit
) {
    val density = LocalDensity.current

    val animWidth by animateDpAsState(
        targetValue = window.widthDp.dp,
        animationSpec = AnimationEngine.windowSpec(animationPreset),
        label = "win_w"
    )
    val animHeight by animateDpAsState(
        targetValue = window.heightDp.dp,
        animationSpec = AnimationEngine.windowSpec(animationPreset),
        label = "win_h"
    )
    val animX by animateDpAsState(
        targetValue = window.xDp.dp,
        animationSpec = AnimationEngine.windowSpec(animationPreset),
        label = "win_x"
    )
    val animY by animateDpAsState(
        targetValue = window.yDp.dp,
        animationSpec = AnimationEngine.windowSpec(animationPreset),
        label = "win_y"
    )
    val focusAlpha by animateFloatAsState(
        targetValue = if (isFocused) themeConfig.windowAlpha else (themeConfig.windowAlpha * 0.92f).coerceAtLeast(0.6f),
        animationSpec = AnimationEngine.floatSpec(animationPreset, 120),
        label = "win_alpha"
    )

    val cornerRadius = if (window.isMaximized) 4.dp else themeConfig.windowCornerRadiusDp.dp
    val shape = RoundedCornerShape(cornerRadius)
    val borderColor = if (isFocused) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.85f)
    } else {
        MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
    }

    Box(
        modifier = Modifier
            .offset {
                with(density) {
                    IntOffset(animX.toPx().roundToInt(), animY.toPx().roundToInt())
                }
            }
            .size(width = animWidth, height = animHeight)
            .zIndex(window.zIndex.toFloat())
            .shadow(if (isFocused) 16.dp else 6.dp, shape)
            .clip(shape)
            .background(MaterialTheme.colorScheme.surface.copy(alpha = focusAlpha))
            .border(
                width = themeConfig.windowBorderWidthDp.dp,
                color = borderColor,
                shape = shape
            )
            .pointerInput(window.windowId) {
                detectTapGestures(onPress = {
                    if (!isFocused) onFocus()
                })
            }
            .testTag("window_${window.appId.id}")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Linux-inspired Window Title Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(40.dp)
                    .background(
                        if (isFocused) {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.96f)
                        } else {
                            MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)
                        }
                    )
                    .pointerInput(window.windowId) {
                        detectTapGestures(
                            onTap = { onFocus() },
                            onDoubleTap = { onToggleMaximize() }
                        )
                    }
                    .pointerInput(window.windowId) {
                        detectDragGestures(
                            onDragStart = { onFocus() },
                            onDragEnd = { onDragEnd() },
                            onDragCancel = { onDragEnd() }
                        ) { change, dragAmount ->
                            change.consume()
                            with(density) {
                                onDragDelta(dragAmount.x.toDp().value, dragAmount.y.toDp().value)
                            }
                        }
                    }
                    .padding(horizontal = 10.dp)
                    .testTag("window_titlebar_${window.appId.id}"),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = window.appId.iconVector(),
                    contentDescription = window.title,
                    tint = if (isFocused) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = window.title,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = if (isFocused) FontWeight.SemiBold else FontWeight.Normal,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                // Window Control Buttons (48dp touch-friendly wrapper or generous spacing)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    WindowCaptionButton(
                        color = Color(0xFFF59E0B),
                        icon = Icons.Rounded.HorizontalRule,
                        contentDescription = "Minimize ${window.title}",
                        tag = "window_min_${window.appId.id}",
                        onClick = onMinimize
                    )
                    WindowCaptionButton(
                        color = Color(0xFF10B981),
                        icon = if (window.isMaximized) Icons.Rounded.FilterNone else Icons.Rounded.CropSquare,
                        contentDescription = if (window.isMaximized) "Restore ${window.title}" else "Maximize ${window.title}",
                        tag = "window_max_${window.appId.id}",
                        onClick = onToggleMaximize
                    )
                    WindowCaptionButton(
                        color = Color(0xFFEF4444),
                        icon = Icons.Rounded.Close,
                        contentDescription = "Close ${window.title}",
                        tag = "window_close_${window.appId.id}",
                        onClick = onClose
                    )
                }
            }

            // Thin divider
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
            )

            // Window Body
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                content()
            }
        }

        // Visible Corner Resize Handle (hidden when maximized)
        if (!window.isMaximized) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f),
                shape = RoundedCornerShape(topStart = 8.dp),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(28.dp)
                    .pointerInput(window.windowId) {
                        detectDragGestures(
                            onDragStart = { onFocus() }
                        ) { change, dragAmount ->
                            change.consume()
                            with(density) {
                                onResizeDelta(dragAmount.x.toDp().value, dragAmount.y.toDp().value)
                            }
                        }
                    }
                    .testTag("window_resize_${window.appId.id}")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.DragIndicator,
                        contentDescription = "Resize ${window.title}",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun WindowCaptionButton(
    color: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    tag: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(28.dp)
            .clip(CircleShape)
            .background(color.copy(alpha = 0.18f))
            .border(1.dp, color.copy(alpha = 0.55f), CircleShape)
            .clickable(onClick = onClick)
            .testTag(tag),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = color,
            modifier = Modifier.size(14.dp)
        )
    }
}
