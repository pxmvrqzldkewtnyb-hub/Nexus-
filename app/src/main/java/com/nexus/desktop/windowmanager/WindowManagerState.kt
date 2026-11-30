package com.nexus.desktop.windowmanager

import com.nexus.desktop.common.BuiltinAppId
import com.nexus.desktop.common.DesktopWindow
import com.nexus.desktop.common.WindowBounds
import com.nexus.desktop.common.WindowSnapZone
import java.util.UUID

class WindowManagerController(
    initialRememberedBounds: Map<String, WindowBounds> = emptyMap()
) {
    private val rememberedBounds = initialRememberedBounds.toMutableMap()
    private val preMaximizeBounds = mutableMapOf<String, WindowBounds>()
    private var nextZIndex = 10

    fun getRememberedBounds(): Map<String, WindowBounds> = rememberedBounds.toMap()

    fun openOrFocusApp(
        currentWindows: List<DesktopWindow>,
        appId: BuiltinAppId,
        desktopWidthDp: Float,
        desktopHeightDp: Float,
        rememberPositions: Boolean,
        allowMultiple: Boolean = false,
        launchArg: String? = null
    ): Pair<List<DesktopWindow>, String> {
        if (!allowMultiple) {
            val existing = currentWindows.find { it.appId == appId }
            if (existing != null) {
                val updated = currentWindows.map { w ->
                    if (w.windowId == existing.windowId) {
                        w.copy(
                            isMinimized = false,
                            zIndex = ++nextZIndex,
                            launchArg = launchArg ?: w.launchArg
                        )
                    } else w
                }
                return updated to existing.windowId
            }
        }

        val safeW = desktopWidthDp.coerceAtLeast(300f)
        val safeH = desktopHeightDp.coerceAtLeast(380f)

        val remembered = if (rememberPositions) rememberedBounds[appId.id] else null
        val cascadeOffset = (currentWindows.size % 5) * 14f
        val width = (remembered?.widthDp ?: (safeW * appId.defaultWidthFraction))
            .coerceIn(220f, (safeW - 8f).coerceAtLeast(220f))
        val height = (remembered?.heightDp ?: (safeH * appId.defaultHeightFraction))
            .coerceIn(200f, (safeH - 8f).coerceAtLeast(200f))
        val x = (remembered?.xDp ?: (((safeW - width) / 2f) + cascadeOffset))
            .coerceIn(4f, (safeW - width - 4f).coerceAtLeast(4f))
        val y = (remembered?.yDp ?: (16f + cascadeOffset))
            .coerceIn(4f, (safeH - height - 4f).coerceAtLeast(4f))

        val newId = "win_${appId.id}_${UUID.randomUUID().toString().take(6)}"
        val newWin = DesktopWindow(
            windowId = newId,
            appId = appId,
            title = appId.defaultTitle,
            xDp = x,
            yDp = y,
            widthDp = width,
            heightDp = height,
            isMinimized = false,
            isMaximized = false,
            zIndex = ++nextZIndex,
            launchArg = launchArg
        )
        if (rememberPositions) {
            rememberedBounds[appId.id] = WindowBounds(x, y, width, height)
        }
        return (currentWindows + newWin) to newId
    }

    fun focusWindow(currentWindows: List<DesktopWindow>, windowId: String): List<DesktopWindow> {
        val target = currentWindows.find { it.windowId == windowId } ?: return currentWindows
        val newZ = ++nextZIndex
        return currentWindows.map { w ->
            if (w.windowId == target.windowId) {
                w.copy(isMinimized = false, zIndex = newZ)
            } else w
        }
    }

    fun minimizeWindow(currentWindows: List<DesktopWindow>, windowId: String): List<DesktopWindow> {
        return currentWindows.map { w ->
            if (w.windowId == windowId) w.copy(isMinimized = true) else w
        }
    }

    fun toggleMaximizeOrRestore(
        currentWindows: List<DesktopWindow>,
        windowId: String,
        desktopWidthDp: Float,
        desktopHeightDp: Float
    ): List<DesktopWindow> {
        val safeW = desktopWidthDp.coerceAtLeast(260f)
        val safeH = desktopHeightDp.coerceAtLeast(260f)
        return currentWindows.map { w ->
            if (w.windowId != windowId) return@map w
            if (!w.isMaximized) {
                preMaximizeBounds[w.windowId] = WindowBounds(w.xDp, w.yDp, w.widthDp, w.heightDp)
                w.copy(
                    xDp = 0f,
                    yDp = 0f,
                    widthDp = safeW,
                    heightDp = safeH,
                    isMaximized = true,
                    isMinimized = false,
                    zIndex = ++nextZIndex
                )
            } else {
                val prev = preMaximizeBounds.remove(w.windowId)
                    ?: WindowBounds(14f, 20f, (safeW * 0.9f).coerceAtLeast(220f), (safeH * 0.7f).coerceAtLeast(200f))
                w.copy(
                    xDp = prev.xDp.coerceIn(0f, (safeW - prev.widthDp).coerceAtLeast(0f)),
                    yDp = prev.yDp.coerceIn(0f, (safeH - 56f).coerceAtLeast(0f)),
                    widthDp = prev.widthDp.coerceIn(220f, safeW),
                    heightDp = prev.heightDp.coerceIn(200f, safeH),
                    isMaximized = false,
                    zIndex = ++nextZIndex
                )
            }
        }
    }

    fun closeWindow(currentWindows: List<DesktopWindow>, windowId: String): List<DesktopWindow> {
        preMaximizeBounds.remove(windowId)
        return currentWindows.filterNot { it.windowId == windowId }
    }

    fun moveWindow(
        currentWindows: List<DesktopWindow>,
        windowId: String,
        dxDp: Float,
        dyDp: Float,
        desktopWidthDp: Float,
        desktopHeightDp: Float,
        rememberPositions: Boolean
    ): Pair<List<DesktopWindow>, WindowSnapZone> {
        val safeW = desktopWidthDp.coerceAtLeast(260f)
        val safeH = desktopHeightDp.coerceAtLeast(260f)
        var snapZone = WindowSnapZone.NONE
        val updated = currentWindows.map { w ->
            if (w.windowId != windowId) return@map w
            val activeW = if (w.isMaximized) (safeW * w.appId.defaultWidthFraction).coerceAtLeast(220f) else w.widthDp
            val activeH = if (w.isMaximized) (safeH * w.appId.defaultHeightFraction).coerceAtLeast(200f) else w.heightDp
            val newX = (w.xDp + dxDp).coerceIn(-activeW * 0.35f, safeW - 72f)
            val newY = (w.yDp + dyDp).coerceIn(0f, (safeH - 48f).coerceAtLeast(0f))
            snapZone = detectSnapZone(newX, newY, activeW, safeW)
            val bounds = WindowBounds(newX, newY, activeW, activeH)
            if (rememberPositions) rememberedBounds[w.appId.id] = bounds
            w.copy(
                xDp = newX,
                yDp = newY,
                widthDp = activeW,
                heightDp = activeH,
                isMaximized = false
            )
        }
        return updated to snapZone
    }

    fun applySnapZone(
        currentWindows: List<DesktopWindow>,
        windowId: String,
        snapZone: WindowSnapZone,
        desktopWidthDp: Float,
        desktopHeightDp: Float,
        rememberPositions: Boolean
    ): List<DesktopWindow> {
        if (snapZone == WindowSnapZone.NONE) return currentWindows
        val safeW = desktopWidthDp.coerceAtLeast(260f)
        val safeH = desktopHeightDp.coerceAtLeast(260f)
        return currentWindows.map { w ->
            if (w.windowId != windowId) return@map w
            val snapped = when (snapZone) {
                WindowSnapZone.LEFT_HALF -> {
                    preMaximizeBounds[w.windowId] = WindowBounds(w.xDp, w.yDp, w.widthDp, w.heightDp)
                    w.copy(xDp = 0f, yDp = 0f, widthDp = (safeW / 2f).coerceAtLeast(180f), heightDp = safeH, isMaximized = false)
                }
                WindowSnapZone.RIGHT_HALF -> {
                    preMaximizeBounds[w.windowId] = WindowBounds(w.xDp, w.yDp, w.widthDp, w.heightDp)
                    val halfW = (safeW / 2f).coerceAtLeast(180f)
                    w.copy(xDp = safeW - halfW, yDp = 0f, widthDp = halfW, heightDp = safeH, isMaximized = false)
                }
                WindowSnapZone.MAXIMIZE -> {
                    preMaximizeBounds[w.windowId] = WindowBounds(w.xDp, w.yDp, w.widthDp, w.heightDp)
                    w.copy(xDp = 0f, yDp = 0f, widthDp = safeW, heightDp = safeH, isMaximized = true)
                }
                WindowSnapZone.NONE -> w
            }
            if (rememberPositions && !snapped.isMaximized) {
                rememberedBounds[w.appId.id] = WindowBounds(snapped.xDp, snapped.yDp, snapped.widthDp, snapped.heightDp)
            }
            snapped
        }
    }

    fun resizeWindow(
        currentWindows: List<DesktopWindow>,
        windowId: String,
        dwDp: Float,
        dhDp: Float,
        desktopWidthDp: Float,
        desktopHeightDp: Float,
        rememberPositions: Boolean
    ): List<DesktopWindow> {
        val safeW = desktopWidthDp.coerceAtLeast(260f)
        val safeH = desktopHeightDp.coerceAtLeast(260f)
        return currentWindows.map { w ->
            if (w.windowId != windowId) return@map w
            val maxW = (safeW - w.xDp).coerceAtLeast(220f)
            val maxH = (safeH - w.yDp).coerceAtLeast(200f)
            val newW = (w.widthDp + dwDp).coerceIn(220f, maxW)
            val newH = (w.heightDp + dhDp).coerceIn(200f, maxH)
            if (rememberPositions) {
                rememberedBounds[w.appId.id] = WindowBounds(w.xDp, w.yDp, newW, newH)
            }
            w.copy(widthDp = newW, heightDp = newH, isMaximized = false)
        }
    }

    private fun detectSnapZone(
        xDp: Float,
        yDp: Float,
        widthDp: Float,
        desktopWidthDp: Float
    ): WindowSnapZone {
        if (yDp <= 6f) return WindowSnapZone.MAXIMIZE
        if (xDp <= -14f) return WindowSnapZone.LEFT_HALF
        if (xDp + widthDp >= desktopWidthDp + 14f) return WindowSnapZone.RIGHT_HALF
        return WindowSnapZone.NONE
    }
}
