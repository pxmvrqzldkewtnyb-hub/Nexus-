package com.nexus.desktop

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.MainActivity
import com.nexus.desktop.applications.MathExpressionEvaluator
import com.nexus.desktop.common.BuiltinAppId
import com.nexus.desktop.common.DesktopSettings
import com.nexus.desktop.common.DesktopThemeConfig
import com.nexus.desktop.common.DesktopWidget
import com.nexus.desktop.common.NoteDocument
import com.nexus.desktop.common.WidgetType
import com.nexus.desktop.common.WindowSnapZone
import com.nexus.desktop.storage.NexusStorageRepository
import com.nexus.desktop.terminal.NexusShellInterpreter
import com.nexus.desktop.windowmanager.WindowManagerController
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NexusDesktopTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun `window manager lifecycle open drag resize minimize maximize restore close`() {
        val wm = WindowManagerController()
        val desktopW = 360f
        val desktopH = 680f

        // Open Terminal & Notes simultaneously
        val (w1, termId) = wm.openOrFocusApp(emptyList(), BuiltinAppId.TERMINAL, desktopW, desktopH, true)
        val (w2, notesId) = wm.openOrFocusApp(w1, BuiltinAppId.NOTES, desktopW, desktopH, true)
        assertEquals(2, w2.size)
        assertTrue(w2.first { it.windowId == notesId }.zIndex > w2.first { it.windowId == termId }.zIndex)

        // Bring Terminal back to front
        val wFocus = wm.focusWindow(w2, termId)
        assertTrue(wFocus.first { it.windowId == termId }.zIndex > wFocus.first { it.windowId == notesId }.zIndex)

        // Drag window
        val origX = wFocus.first { it.windowId == termId }.xDp
        val (wDragged, _) = wm.moveWindow(wFocus, termId, 15f, 20f, desktopW, desktopH, true)
        assertEquals(origX + 15f, wDragged.first { it.windowId == termId }.xDp, 0.5f)

        // Resize window
        val origW = wDragged.first { it.windowId == termId }.widthDp
        val wResized = wm.resizeWindow(wDragged, termId, -20f, -20f, desktopW, desktopH, true)
        assertTrue(wResized.first { it.windowId == termId }.widthDp <= origW)

        // Maximize and Restore
        val wMax = wm.toggleMaximizeOrRestore(wResized, termId, desktopW, desktopH)
        assertTrue(wMax.first { it.windowId == termId }.isMaximized)
        assertEquals(desktopW, wMax.first { it.windowId == termId }.widthDp, 0.5f)

        val wRestored = wm.toggleMaximizeOrRestore(wMax, termId, desktopW, desktopH)
        assertFalse(wRestored.first { it.windowId == termId }.isMaximized)

        // Snap Left Half
        val wSnap = wm.applySnapZone(wRestored, termId, WindowSnapZone.LEFT_HALF, desktopW, desktopH, true)
        assertEquals(desktopW / 2f, wSnap.first { it.windowId == termId }.widthDp, 0.5f)

        // Minimize & Close
        val wMin = wm.minimizeWindow(wSnap, termId)
        assertTrue(wMin.first { it.windowId == termId }.isMinimized)

        val wClosed = wm.closeWindow(wMin, termId)
        assertEquals(1, wClosed.size)
    }

    @Test
    fun `storage persistence notes themes widgets and backup roundtrip`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = NexusStorageRepository(context)
        repo.initializeAndMigrate()

        val testNote = NoteDocument("n_test", "Kernel Notes.md", "Linux desktop test", 123456L)
        repo.saveNotes(listOf(testNote))
        val loadedNotes = repo.loadNotes()
        assertEquals("Kernel Notes.md", loadedNotes.first().title)

        val customTheme = DesktopThemeConfig(
            id = "custom_1",
            name = "Arctic Cobalt",
            accentColorHex = 0xFF06B6D4L,
            wallpaperId = "builtin:obsidian_grid"
        )
        repo.saveActiveTheme(customTheme)
        repo.saveCustomThemes(listOf(customTheme))
        assertEquals("Arctic Cobalt", repo.loadActiveTheme().name)

        val widget = DesktopWidget("w_test", WidgetType.BATTERY, 0, 20f, 30f, 180f, 100f)
        repo.saveWidgets(listOf(widget))
        assertEquals(WidgetType.BATTERY, repo.loadWidgets().first().type)

        val backupJson = repo.exportBackupJson()
        assertTrue(backupJson.contains("Arctic Cobalt"))
        assertTrue(repo.importBackupJson(backupJson).isSuccess)
    }

    @Test
    fun `terminal safe interpreter executes commands and blocks path traversal`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val home = File(context.filesDir, "test_nexus_home").apply {
            deleteRecursively()
            mkdirs()
        }
        val interp = NexusShellInterpreter(
            homeDir = home,
            getSettings = { DesktopSettings() },
            onUpdateTerminalSetting = { _, _ -> "ok" },
            onLaunchBuiltinApp = {},
            getInstalledAppLabels = { emptyList() }
        )

        val mk = interp.execute("mkdir docs", home, emptyList())
        assertEquals("", mk.output)
        val cd = interp.execute("cd docs", home, emptyList())
        val docsDir = cd.newWorkingDir
        assertNotNull(docsDir)
        assertEquals("~/docs", interp.formatVirtualPath(docsDir!!))

        interp.execute("echo hello_nexus > hello.txt", docsDir, emptyList())
        val cat = interp.execute("cat hello.txt", docsDir, emptyList())
        assertTrue(cat.output.contains("hello_nexus"))

        val escapeAttempt = interp.execute("cd ../../../etc", docsDir, emptyList())
        assertTrue(escapeAttempt.output.contains("permission denied"))
    }

    @Test
    fun `calculator scientific expression parser evaluates accurately`() {
        assertEquals(14.0, MathExpressionEvaluator.evaluate("2 + 3 * 4"), 0.0001)
        assertEquals(20.0, MathExpressionEvaluator.evaluate("(2 + 3) * 4"), 0.0001)
        assertEquals(5.0, MathExpressionEvaluator.evaluate("sqrt(25)"), 0.0001)
        assertEquals(1.0, MathExpressionEvaluator.evaluate("sin(90)"), 0.0001)
    }

    @Test
    fun `manifest declares HOME and DEFAULT launcher categories`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val resolved = context.packageManager.queryIntentActivities(homeIntent, PackageManager.MATCH_DEFAULT_ONLY)
        assertTrue(resolved.any { it.activityInfo.packageName == context.packageName })
    }

    @Test
    fun `ui launches terminal window from dock and minimizes and closes`() {
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeBy(1000)
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("dock_pin_terminal").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("window_terminal").assertIsDisplayed()

        composeRule.onNodeWithTag("window_min_terminal").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("window_terminal").assertDoesNotExist()

        composeRule.onNodeWithTag("dock_pin_terminal").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("window_terminal").assertIsDisplayed()

        composeRule.onNodeWithTag("window_close_terminal").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("window_terminal").assertDoesNotExist()
    }
}
