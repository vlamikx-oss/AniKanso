// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.app.shared

import dev.vlamikx.anikanso.feature.home.api.HomeKey
import dev.vlamikx.anikanso.feature.media.api.MediaKey
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/** One instance of the app on a session bus (ADR-0071). */
@OptIn(ExperimentalCoroutinesApi::class) // `currentTime` and `runCurrent`.
class RunningInstanceTest {

    private val desktop = FakeDesktop()
    private val first = desktop.connect()
    private val second = desktop.connect()

    @Test
    fun `the first launch takes the name`() = runTest {
        assertNotNull(running(first))

        assertSame(first, desktop.owners[NAME])
    }

    @Test
    fun `a second launch has the first show its window, and ends`() = runTest {
        val instance = assertNotNull(running(first))

        assertIs<Launch.Ends>(launch(second))

        assertNotNull(withTimeoutOrNull(1) { instance.raises.first() })
        assertSame(first, desktop.owners[NAME])
    }

    @Test
    fun `a launch during the last edits of the one before waits until that has ended`() = runTest {
        assertNotNull(running(first)).closing()

        val launch = async { launch(second) }
        runCurrent()
        assertFalse(launch.isCompleted)
        first.end()

        assertNotNull(assertIs<Launch.Runs>(launch.await()).instance)
        assertSame(second, desktop.owners[NAME])
    }

    @Test
    fun `a launch gives up when the one before never ends`() = runTest {
        assertNotNull(running(first)).closing()

        assertIs<Launch.Ends>(launch(second))

        assertEquals(10_000, currentTime)
    }

    @Test
    fun `a launch ends beside one that hangs, which has the database open`() = runTest {
        running(first)
        first.hangs = true

        assertIs<Launch.Ends>(launch(second))
    }

    @Test
    fun `a launch starts when the one before ends instead of answering`() = runTest {
        running(first)
        first.endsWhenAsked = true

        assertNotNull(running(second))

        assertSame(second, desktop.owners[NAME])
    }

    @Test
    fun `another app of ours runs beside it`() = runTest {
        running(first)

        assertIs<Launch.Runs>(launchAs(DesktopApp.DebugRun.busName, offlineSample = false) { second })
    }

    @Test
    fun `with no bus, or one that fails, the app runs without`() = runTest {
        assertNull(assertIs<Launch.Runs>(launchAs(NAME, offlineSample = false) { null }).instance)

        first.isBroken = true
        assertNull(running(first))
    }

    @Test
    fun `the Offline sample doesn't look for a bus`() = runTest {
        var looked = false

        val launch = launchAs(NAME, offlineSample = true) { first.also { looked = true } }

        assertNull(assertIs<Launch.Runs>(launch).instance)
        assertFalse(looked)
    }

    @Test
    fun `the last screen asked for waits for the window, which comes to the front`() = runTest {
        val instance = assertNotNull(running(first))

        instance.open(HomeKey)
        instance.open(MediaKey(7))

        assertEquals(MediaKey(7), instance.links.first())
        assertNotNull(withTimeoutOrNull(1) { instance.raises.first() })
        assertNull(withTimeoutOrNull(1) { instance.raises.first() })
    }

    @Test
    fun `each app has a name and files of its own`() {
        assertEquals(
            listOf("dev.vlamikx.anikanso", "dev.vlamikx.anikanso.debug", "dev.vlamikx.anikanso.training"),
            DesktopApp.entries.map { it.busName },
        )
        assertEquals("anikanso", DesktopApp.Installed.appDirs().data.parentOrSelf("anikanso"))
        assertEquals("anikanso-debug", DesktopApp.DebugRun.appDirs().data.parentOrSelf("anikanso-debug"))
        val training = DesktopApp.AotTraining.appDirs()
        assertTrue(DesktopApp.entries.take(2).none { it.appDirs().data == training.data })
    }

    private suspend fun launch(bus: SessionBus): Launch = launchAs(NAME, offlineSample = false) { bus }

    private suspend fun running(bus: SessionBus): RunningInstance? = assertIs<Launch.Runs>(launch(bus)).instance
}

/** The name of the folder itself, or on Windows and macOS of the one around it. */
private fun java.nio.file.Path.parentOrSelf(name: String): String? =
    listOf(this, parent).map { it.fileName.toString() }.firstOrNull { it == name }

private val NAME = DesktopApp.Installed.busName
