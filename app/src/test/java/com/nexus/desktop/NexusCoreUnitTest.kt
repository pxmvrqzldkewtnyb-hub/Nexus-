package com.nexus.desktop

import com.nexus.desktop.applications.MathExpressionEvaluator
import com.nexus.desktop.codestudio.CodeLanguage
import com.nexus.desktop.common.BuiltinAppId
import com.nexus.desktop.common.DesktopSettings
import com.nexus.desktop.common.WindowSnapZone
import com.nexus.desktop.terminal.NexusShellInterpreter
import com.nexus.desktop.windowmanager.WindowManagerController
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files

class NexusCoreUnitTest {

    @Test
    fun windowManagerLifecycleOpenDragResizeMinimizeMaximizeRestoreClose() {
        val wm = WindowManagerController()
        val desktopW = 360f
        val desktopH = 680f

        val (w1, termId) = wm.openOrFocusApp(emptyList(), BuiltinAppId.TERMINAL, desktopW, desktopH, true)
        val (w2, notesId) = wm.openOrFocusApp(w1, BuiltinAppId.NOTES, desktopW, desktopH, true)
        assertEquals(2, w2.size)
        assertTrue(w2.first { it.windowId == notesId }.zIndex > w2.first { it.windowId == termId }.zIndex)

        val wFocus = wm.focusWindow(w2, termId)
        assertTrue(wFocus.first { it.windowId == termId }.zIndex > wFocus.first { it.windowId == notesId }.zIndex)

        val origX = wFocus.first { it.windowId == termId }.xDp
        val (wDragged, _) = wm.moveWindow(wFocus, termId, 15f, 20f, desktopW, desktopH, true)
        assertEquals(origX + 15f, wDragged.first { it.windowId == termId }.xDp, 0.5f)

        val origW = wDragged.first { it.windowId == termId }.widthDp
        val wResized = wm.resizeWindow(wDragged, termId, -20f, -20f, desktopW, desktopH, true)
        assertTrue(wResized.first { it.windowId == termId }.widthDp <= origW)

        val wMax = wm.toggleMaximizeOrRestore(wResized, termId, desktopW, desktopH)
        assertTrue(wMax.first { it.windowId == termId }.isMaximized)
        assertEquals(desktopW, wMax.first { it.windowId == termId }.widthDp, 0.5f)

        val wRestored = wm.toggleMaximizeOrRestore(wMax, termId, desktopW, desktopH)
        assertFalse(wRestored.first { it.windowId == termId }.isMaximized)

        val wSnap = wm.applySnapZone(wRestored, termId, WindowSnapZone.LEFT_HALF, desktopW, desktopH, true)
        assertEquals(desktopW / 2f, wSnap.first { it.windowId == termId }.widthDp, 0.5f)

        val wMin = wm.minimizeWindow(wSnap, termId)
        assertTrue(wMin.first { it.windowId == termId }.isMinimized)

        val wClosed = wm.closeWindow(wMin, termId)
        assertEquals(1, wClosed.size)
    }

    @Test
    fun terminalSafeInterpreterCommandsAndSandboxGuard() {
        val home = Files.createTempDirectory("nexus_home_test").toFile()
        try {
            val interp = NexusShellInterpreter(
                homeDir = home,
                getSettings = { DesktopSettings() },
                onUpdateTerminalSetting = { _, _ -> "ok" },
                onLaunchBuiltinApp = {},
                getInstalledAppLabels = { emptyList() }
            )

            assertEquals("~", interp.execute("pwd", home, emptyList()).output)
            interp.execute("mkdir projects", home, emptyList())
            val cd = interp.execute("cd projects", home, emptyList())
            val projectsDir = cd.newWorkingDir
            assertNotNull(projectsDir)
            assertEquals("~/projects", interp.formatVirtualPath(projectsDir!!))

            interp.execute("echo hello_nexus > readme.txt", projectsDir, emptyList())
            val cat = interp.execute("cat readme.txt", projectsDir, emptyList())
            assertTrue(cat.output.contains("hello_nexus"))

            val ls = interp.execute("ls", projectsDir, emptyList())
            assertTrue(ls.output.contains("readme.txt"))

            val escape = interp.execute("cd ../../../etc", projectsDir, emptyList())
            assertTrue(escape.output.contains("permission denied"))
        } finally {
            home.deleteRecursively()
        }
    }

    @Test
    fun calculatorScientificParserEvaluatesExpressions() {
        assertEquals(14.0, MathExpressionEvaluator.evaluate("2 + 3 * 4"), 0.0001)
        assertEquals(20.0, MathExpressionEvaluator.evaluate("(2 + 3) * 4"), 0.0001)
        assertEquals(5.0, MathExpressionEvaluator.evaluate("sqrt(25)"), 0.0001)
        assertEquals(1.0, MathExpressionEvaluator.evaluate("sin(90)"), 0.0001)
        assertEquals(8.0, MathExpressionEvaluator.evaluate("2^3"), 0.0001)
    }

    @Test
    fun codeStudioDetectsAllSupportedLanguagesHonesty() {
        assertEquals(CodeLanguage.PYTHON, CodeLanguage.fromFileName("main.py"))
        assertEquals(CodeLanguage.KOTLIN, CodeLanguage.fromFileName("App.kt"))
        assertEquals(CodeLanguage.RUST, CodeLanguage.fromFileName("lib.rs"))
        assertEquals(CodeLanguage.ASSEMBLY, CodeLanguage.fromFileName("boot.asm"))
        assertFalse(CodeLanguage.PYTHON.supportsLocalCompile)
        assertTrue(CodeLanguage.JSON.supportsLocalSandboxEval)
    }
}
