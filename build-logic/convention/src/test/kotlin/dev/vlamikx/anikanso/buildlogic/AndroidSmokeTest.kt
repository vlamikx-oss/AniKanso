// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.buildlogic

import dev.vlamikx.anikanso.buildlogic.StandInSmoke.Flow
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import java.io.File
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** `scripts/ci/android-smoke.sh` on a device that adb loses, with stand-ins for the device's tools (ADR-0060). */
class AndroidSmokeTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val smoke by lazy { StandInSmoke(folder.root) }

    @Test
    fun `waits for an offline device and has adb connect to it again`() {
        smoke.offlineAnswers = 3
        smoke.flows = listOf(Flow.PASSES)

        val result = run()

        assertEquals(0, result.code, result.output)
        assertContains(result.output, "the device isn't ready (error: device offline)")
        val calls = smoke.calls()
        assertTrue(calls.indexOf("adb reconnect offline") in 0..<calls.indexOfFirst { it.startsWith("adb install") })
    }

    @Test
    fun `blames the device when it never comes online`() {
        smoke.offlineAnswers = 100_000

        val result = run("DEVICE_TIMEOUT_SECONDS" to "1")

        assertBlamesDevice(result, "wasn't online and booted within 1 s (error: device offline)")
        assertEquals(0, smoke.flowsRun())
    }

    @Test
    fun `blames the device when it goes offline during the install`() {
        smoke.installError = "adb: protocol fault (couldn't read status)"

        assertBlamesDevice(run(), "went offline during the install")
        assertEquals(0, smoke.flowsRun())
    }

    @Test
    fun `names adb's message when the install fails on a live device`() {
        smoke.installError = "Failure [INSTALL_FAILED_INSUFFICIENT_STORAGE]"

        val result = run()

        assertEquals(1, result.code, result.output)
        assertContains(result.output, "adb could not install")
        assertFalse("AF-RELEASE-05" in result.output, result.output)
    }

    @Test
    fun `an attempt that lost the device is repeated and doesn't count`() {
        smoke.flows = listOf(Flow.LOSES_DEVICE, Flow.FAILS, Flow.LOSES_DEVICE, Flow.PASSES)

        val result = run()

        assertEquals(0, result.code, result.output)
        assertContains(result.output, "passed the smoke flow (attempt 2 of 2)")
        assertEquals(4, smoke.flowsRun())
        assertTrue(File(smoke.work, "maestro/attempt-1-lost-1").isDirectory)
    }

    @Test
    fun `knows a lost device by every error Maestro reports it with`() {
        smoke.flows = listOf(Flow.LOSES_DEVICE_IN_A_COMMAND, Flow.LOSES_DEVICE_WITHOUT_REASON, Flow.PASSES)

        val result = run()

        assertEquals(0, result.code, result.output)
        assertContains(result.output, "passed the smoke flow (attempt 1 of 2)")
    }

    @Test
    fun `losing the device doesn't give a failing app more attempts`() {
        smoke.flows = listOf(Flow.LOSES_DEVICE, Flow.FAILS)

        val result = run()

        assertBlamesApp(result)
        assertEquals(3, smoke.flowsRun())
    }

    @Test
    fun `a crash of the app counts although the device was lost too`() {
        smoke.flows = listOf(Flow.CRASHES_AND_LOSES_DEVICE)

        val result = run()

        assertBlamesApp(result)
        assertEquals(2, smoke.flowsRun())
    }

    @Test
    fun `a flow that failed before the device was lost counts`() {
        smoke.flows = listOf(Flow.FAILS_THEN_LOSES_DEVICE)

        val result = run()

        assertBlamesApp(result)
        assertEquals(2, smoke.flowsRun())
    }

    @Test
    fun `an earlier crash doesn't make a lost attempt the app's failure`() {
        smoke.flows = listOf(Flow.CRASHES_AND_LOSES_DEVICE, Flow.LOSES_DEVICE, Flow.PASSES)

        val result = run()

        assertEquals(0, result.code, result.output)
        assertEquals(3, smoke.flowsRun())
        assertContains(File(smoke.work, "crash.log").readText(), "Process: dev.vlamikx.anikanso")
    }

    @Test
    fun `names both when the app fails and then the device dies`() {
        smoke.flows = listOf(Flow.FAILS, Flow.KILLS_DEVICE)

        val result = run("DEVICE_TIMEOUT_SECONDS" to "1")

        assertEquals(1, result.code, result.output)
        assertContains(result.output, "[AF-RELEASE-05] the app failed the flow")
        assertContains(result.output, "and then the emulator or device: it wasn't online and booted within 1 s")
        assertFalse("not the app" in result.output, result.output)
    }

    @Test
    fun `blames the device when every attempt loses it`() {
        smoke.flows = listOf(Flow.LOSES_DEVICE)

        assertBlamesDevice(run(), "lost its connection to adb in 5 attempts")
        assertEquals(5, smoke.flowsRun())
    }

    @Test
    fun `blames the device when it dies during the flow`() {
        smoke.flows = listOf(Flow.KILLS_DEVICE)

        assertBlamesDevice(run("DEVICE_TIMEOUT_SECONDS" to "1"), "wasn't online and booted within 1 s")
        assertEquals(1, smoke.flowsRun())
    }

    private fun run(vararg variables: Pair<String, String>) = smoke.run(mapOf("OFFLINE_SAMPLE" to "true") + variables)

    private fun assertBlamesDevice(result: ScriptResult, reason: String) {
        assertEquals(1, result.code, result.output)
        assertContains(
            result.output,
            "[AF-RELEASE-05] the emulator or device failed the smoke test, not the app: it $reason",
        )
        assertFalse("the minified release app failed" in result.output, result.output)
    }

    private fun assertBlamesApp(result: ScriptResult) {
        assertEquals(1, result.code, result.output)
        assertContains(result.output, "[AF-RELEASE-05] the minified release app failed the smoke flow (attempts: 2)")
        assertFalse("not the app" in result.output, result.output)
    }
}
