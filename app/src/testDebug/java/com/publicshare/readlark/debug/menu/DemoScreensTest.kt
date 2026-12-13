// SPDX-License-Identifier: GPL-3.0-or-later
package com.publicshare.readlark.debug.menu

import com.publicshare.readlark.dev.DevOverrideState
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

/** P1-08 Done when, part 1: the menu lists every screen code in design/README.md, in its order. */
class DemoScreensTest {
    private val repo = File(System.getProperty("readlark.repoRoot"))
    private val readmeCodes = Regex("""^- \[.+]\(screens/([^/]+)/spec\.md\)""", RegexOption.MULTILINE)
        .findAll(File(repo, "design/README.md").readText())
        .map { it.groupValues[1] }
        .toList()

    @Test fun listsEveryReadmeCodeOnceInOrder() {
        assertEquals(56, readmeCodes.size) // "Screens (56)"
        assertEquals(readmeCodes, DemoScreens.all.map { it.code })
    }

    @Test fun everyCodeHasItsDesignFolderAndAPlaceholderNote() {
        DemoScreens.all.forEach { screen ->
            assertTrue(File(repo, "design/screens/${screen.code}/spec.md").isFile, screen.code)
            assertTrue(screen.content != null || screen.note.isNotBlank(), screen.code)
        }
    }

    @Test fun launchExtrasFindScreensAndThemes() {
        assertEquals("RD1-preparing", findScreen("RD1-preparing")?.code)
        assertEquals("dev-icons", findScreen("dev-icons")?.code)
        assertEquals(null, findScreen("nope"))
        assertEquals(ThemeMode.Dark, ThemeMode.from("dark"))
        assertEquals(ThemeMode.System, ThemeMode.from(null))
    }

    @Test fun overridesSurviveARestart(@TempDir dir: File) {
        val file = File(dir, DebugDevOverrides.FILE_NAME)
        assertEquals(DevOverrideState(), DebugDevOverrides.load(file))
        val set = DevOverrideState(
            fakeSynthRealTimeFactor = 0.6,
            thermalStatus = 3,
            force32Bit = true,
            forceLowRam = true,
            pipelineVersionBump = 2,
            clockOffsetMillis = 3_600_000,
            zoneId = "Asia/Kolkata",
        )
        DebugDevOverrides.save(file, set)
        assertEquals(set, DebugDevOverrides.load(file))
        DebugDevOverrides.save(file, DevOverrideState())
        assertEquals(DevOverrideState(), DebugDevOverrides.load(file))
    }
}
