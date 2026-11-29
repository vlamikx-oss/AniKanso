// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.app.shared

import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.WindowState
import dev.vlamikx.anikanso.core.testing.InMemorySettingsFile
import kotlinx.coroutines.test.runTest
import java.awt.Rectangle
import kotlin.test.Test
import kotlin.test.assertEquals

class SavedWindowTest {

    private val file = InMemorySettingsFile()

    private val screen = Rectangle(0, 0, 1920, 1080)

    @Test
    fun aClosedWindowReopensAtTheSizeAndPositionItWasLeftAt() = runTest {
        file.withStore { store ->
            store.saveWindowPlacement(
                WindowState(position = WindowPosition(120.dp, 80.dp), size = DpSize(900.dp, 700.dp)),
            )
        }

        val reopened = file.withStore { store -> store.restoredWindowState(listOf(screen)) }

        assertEquals(WindowPosition(120.dp, 80.dp), reopened.position)
        assertEquals(DpSize(900.dp, 700.dp), reopened.size)
    }

    @Test
    fun aWindowLeftOnAScreenThatIsGoneReopensWhereTheSystemPutsNewWindows() = runTest {
        // Left on a second screen to the right, which was unplugged since.
        file.withStore { store ->
            store.saveWindowPlacement(
                WindowState(position = WindowPosition(2100.dp, 80.dp), size = DpSize(900.dp, 700.dp)),
            )
        }

        val reopened = file.withStore { store -> store.restoredWindowState(listOf(screen)) }

        assertEquals(WindowPosition.PlatformDefault, reopened.position)
        assertEquals(DpSize(900.dp, 700.dp), reopened.size)
    }

    @Test
    fun theFirstLaunchOpensWhereTheSystemPutsNewWindowsAtTheDefaultSize() = runTest {
        val opened = file.withStore { store -> store.restoredWindowState(listOf(screen)) }

        assertEquals(WindowPosition.PlatformDefault, opened.position)
        assertEquals(DpSize(800.dp, 600.dp), opened.size)
        assertEquals(WindowPlacement.Floating, opened.placement)
    }

    @Test
    fun aMaximizedWindowReopensMaximizedAndKeepsTheSizeItHadBeforeForWhenItIsRestored() = runTest {
        file.withStore { store ->
            store.saveWindowPlacement(
                WindowState(
                    placement = WindowPlacement.Maximized,
                    position = WindowPosition(0.dp, 0.dp),
                    size = DpSize(1920.dp, 1080.dp),
                ),
                lastFloating = FloatingBounds(WindowPosition(200.dp, 100.dp), DpSize(900.dp, 700.dp)),
            )
        }

        val reopened = file.withStore { store -> store.restoredWindowState(listOf(screen)) }

        assertEquals(WindowPlacement.Maximized, reopened.placement)
        assertEquals(WindowPosition(200.dp, 100.dp), reopened.position)
        assertEquals(DpSize(900.dp, 700.dp), reopened.size)
    }

    @Test
    fun aWindowTooBigForTheScreensLeftReopensAtTheDefaultSize() = runTest {
        // Filled a large second screen, which was unplugged since.
        file.withStore { store ->
            store.saveWindowPlacement(
                WindowState(position = WindowPosition(1920.dp, 0.dp), size = DpSize(2560.dp, 1400.dp)),
            )
        }

        val reopened = file.withStore { store -> store.restoredWindowState(listOf(screen)) }

        assertEquals(WindowPosition.PlatformDefault, reopened.position)
        assertEquals(DpSize(800.dp, 600.dp), reopened.size)
    }

    @Test
    fun aWindowWhosePositionTheSystemNeverToldKeepsItsSize() = runTest {
        file.withStore { store -> store.saveWindowPlacement(WindowState(size = DpSize(900.dp, 700.dp))) }

        val reopened = file.withStore { store -> store.restoredWindowState(listOf(screen)) }

        assertEquals(WindowPosition.PlatformDefault, reopened.position)
        assertEquals(DpSize(900.dp, 700.dp), reopened.size)
    }
}
