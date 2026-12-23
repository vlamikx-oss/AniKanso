// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.buildlogic

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import java.io.File
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals

/** `scripts/ci/desktop-smoke.sh` with a stand-in for the packaged app, and for AniList, which it asks first (ADR-0077). */
class DesktopSmokeTest {
    @get:Rule
    val aniList = StandInAniList()

    @get:Rule
    val folder = TemporaryFolder()

    private val scripts =
        File(checkNotNull(System.getProperty("anikanso.ciScripts")) { "Run through Gradle's test task." })

    @Test
    fun `it draws Home and then loads a Chart, each as a new user`() {
        aniList.answer(200, "{}")

        val result = smoke()

        assertEquals(0, result.code, result.output)
        assertContains(result.output, "Home drawn in 812 ms")
        assertContains(result.output, "the first Chart loaded with 15 titles")
        assertEquals(listOf("--smoke-test: 0 files", "--smoke-test=live: 0 files"), starts())
        assertEquals(listOf("session"), busesFile.readLines(), "both starts in one D-Bus session")
    }

    @Test
    fun `an outage skips the live start with a warning`() {
        aniList.answer(503, "")

        val result = smoke("GITHUB_ACTIONS" to "true")

        assertEquals(0, result.code, result.output)
        assertContains(result.output, "::warning::AniList isn't answering (HTTP 503)")
        assertEquals(listOf("--smoke-test: 0 files"), starts())
    }

    @Test
    fun `an outage fails when skipping is off`() {
        aniList.answer(503, "")

        val result = smoke("SKIP_ON_OUTAGE" to "false")

        assertEquals(1, result.code, result.output)
        assertContains(result.output, "[AF-RELEASE-06] AniList isn't answering")
        assertEquals(listOf("--smoke-test: 0 files"), starts())
    }

    @Test
    fun `an app that can't load the Chart fails with its output`() {
        aniList.answer(200, "{}")

        val result = smoke(live = "echo 'SSLHandshakeException' >&2; exit 1")

        assertEquals(1, result.code, result.output)
        assertContains(result.output, "SSLHandshakeException")
        assertContains(
            result.output,
            Regex("\\[AF-RELEASE-06] the packaged desktop app exited with code 1.*Fix:.*Why:"),
        )
    }

    @Test
    fun `an app that says nothing of the Chart fails`() {
        aniList.answer(200, "{}")

        val result = smoke(live = "exit 0")

        assertEquals(1, result.code, result.output)
        assertContains(result.output, "exited with code 0, but it didn't load Discover's first Chart")
    }

    @Test
    fun `the Offline sample never asks AniList`() {
        aniList.answer(503, "")

        val result = smoke("OFFLINE_SAMPLE" to "true")

        assertEquals(0, result.code, result.output)
        assertEquals(0, aniList.requests)
        assertEquals(2, starts().size)
    }

    /** Runs the script on an app that prints what the real one does, or runs [live] when it is started live. */
    private fun smoke(
        vararg variables: Pair<String, String>,
        live: String = "echo 'anikanso: smoke test: the first Chart loaded with 15 titles'",
    ): Result {
        // Starts the app with no display, as xvfb-run would with one.
        executable("bin/xvfb-run", "shift 2\nexec \"$@\"")
        executable("bin/dbus-run-session", "echo session >>\"\$BUSES\"\nshift\nexec \"$@\"")
        executable(
            "AniKanso/bin/AniKanso",
            """
            echo "$1: $(find "${'$'}XDG_DATA_HOME" -type f | wc -l | tr -d ' ') files" >>"${'$'}STARTS"
            echo kept >"${'$'}XDG_DATA_HOME/file"
            echo 'anikanso: smoke test: Home drawn in 812 ms'
            if [ "$1" = --smoke-test=live ]; then $live; fi
            """.trimIndent(),
        )
        val command =
            listOf(File(scripts, "desktop-smoke.sh"), File(folder.root, "AniKanso"), File(folder.root, "work"))
        val process = ProcessBuilder(listOf("sh") + command.map { it.invariantSeparatorsPath })
            .redirectErrorStream(true)
            .apply {
                // Only what the test sets, not what the machine or the CI run that starts it has.
                environment() -= listOf(
                    "GITHUB_ACTIONS",
                    "SKIP_ON_OUTAGE",
                    "OFFLINE_SAMPLE",
                    "SMOKE_ON_OWN_BUS",
                    "SMOKE_TIMEOUT",
                )
                environment() += mapOf(
                    "PATH" to File(folder.root, "bin").path + File.pathSeparator + System.getenv("PATH"),
                    "STARTS" to startsFile.invariantSeparatorsPath,
                    "BUSES" to busesFile.invariantSeparatorsPath,
                    "ANILIST_URL" to aniList.url,
                    "PROBE_TIMEOUT_SECONDS" to "3",
                ) + variables
            }.start()
        val output = process.inputStream.bufferedReader().readText()
        return Result(process.waitFor(), output)
    }

    private fun executable(path: String, script: String) {
        File(folder.root, path).apply {
            parentFile.mkdirs()
            writeText("#!/bin/sh\n$script\n")
            setExecutable(true)
        }
    }

    private val startsFile get() = File(folder.root, "starts.txt")

    /** Has a line for each D-Bus session the script started. */
    private val busesFile get() = File(folder.root, "buses.txt")

    /** Each start of the app: its argument, and how many files of an earlier one it found. */
    private fun starts(): List<String> = if (startsFile.exists()) startsFile.readLines() else emptyList()

    private class Result(val code: Int, val output: String)
}
