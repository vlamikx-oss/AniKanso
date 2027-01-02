// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.buildlogic

import org.junit.Rule
import org.junit.rules.TemporaryFolder
import java.io.File
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse

/** `scripts/ci/desktop-smoke.sh` with a stand-in for the packaged app, and for AniList, which it asks first (ADR-0077). */
class DesktopSmokeTest {
    @get:Rule
    val aniList = StandInAniList()

    @get:Rule
    val folder = TemporaryFolder()

    private val scripts =
        File(checkNotNull(System.getProperty("anikanso.ciScripts")) { "Run through Gradle's test task." })

    @Test
    fun `it draws Home five times and then loads a Chart, each as a new user`() {
        aniList.answer(200, "{}")

        val result = smoke()

        assertEquals(0, result.code, result.output)
        assertContains(result.output, "Home drawn in 812 ms")
        assertContains(result.output, "Home drawn in a median of 812 ms over 5 starts")
        assertContains(result.output, "the first Chart loaded with 15 titles")
        assertEquals(offlineStarts + "--smoke-test=live: 0 files, -XX:AOTMode=on", starts())
        assertEquals(listOf("session"), busesFile.readLines(), "all starts in one D-Bus session")
    }

    @Test
    fun `the median of the starts goes to the job summary, and one over the budget passes`() {
        val result = smoke("OFFLINE_SAMPLE" to "true", times = listOf(3000, 900, 1600, 1501, 1400))

        assertEquals(0, result.code, result.output)
        assertEquals(
            "Desktop: Home drawn in a median of 1501 ms over 5 starts (3000 900 1600 1501 1400 ms); " +
                "a release may take 1500 ms.\n",
            summaryFile.readText(),
        )
    }

    @Test
    fun `a median over the budget fails a release, before AniList is asked`() {
        aniList.answer(200, "{}")

        val result = smoke("FAIL_OVER_BUDGET" to "true", times = listOf(3000, 900, 1600, 1501, 1400))

        assertEquals(1, result.code, result.output)
        assertContains(
            result.output,
            Regex("\\[AF-RELEASE-10] .* a median of 1501 ms, over 1500 ms, at .*Fix:.*Why:"),
        )
        assertEquals(0, aniList.requests)
    }

    @Test
    fun `a median at the budget passes a release, whatever the slowest start took`() {
        val result = smoke(
            "FAIL_OVER_BUDGET" to "true",
            "OFFLINE_SAMPLE" to "true",
            times = listOf(9000, 900, 1500, 1501, 1400),
        )

        assertEquals(0, result.code, result.output)
        assertContains(result.output, "a median of 1500 ms")
    }

    @Test
    fun `once starts the app a single time and times nothing`() {
        val result = smoke("FAIL_OVER_BUDGET" to "true", times = listOf(9000), options = listOf("--once"))

        assertEquals(0, result.code, result.output)
        assertEquals(offlineStarts.take(1), starts())
        assertFalse(summaryFile.exists())
        assertEquals(0, aniList.requests)
    }

    @Test
    fun `an outage skips the live start with a warning`() {
        aniList.answer(503, "")

        val result = smoke("GITHUB_ACTIONS" to "true")

        assertEquals(0, result.code, result.output)
        assertContains(result.output, "::warning::AniList isn't answering (HTTP 503)")
        assertEquals(offlineStarts, starts())
    }

    @Test
    fun `an outage fails when skipping is off`() {
        aniList.answer(503, "")

        val result = smoke("SKIP_ON_OUTAGE" to "false")

        assertEquals(1, result.code, result.output)
        assertContains(result.output, "[AF-RELEASE-06] AniList isn't answering")
        assertEquals(offlineStarts, starts())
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
    fun `an app that takes no name on the bus fails, although it draws Home`() {
        val result = smoke(name = "")

        assertEquals(1, result.code, result.output)
        assertContains(
            result.output,
            Regex("\\[AF-RELEASE-06] .* with code 0, but it didn't take its name on the session bus.*Fix:.*Why:"),
        )
        assertEquals(offlineStarts.take(1), starts())
    }

    @Test
    fun `the Offline sample never asks AniList, and takes no name`() {
        aniList.answer(503, "")

        val result = smoke("OFFLINE_SAMPLE" to "true", name = "")

        assertEquals(0, result.code, result.output)
        assertEquals(0, aniList.requests)
        assertEquals(6, starts().size)
    }

    /**
     * Runs the script with [options] on an app that prints what the real one does, or runs [live] when it is started
     * live. Each start runs [name], which says that the app has its name on the bus. Then it says that Home took the next
     * of [times], and the last one from then on.
     */
    private fun smoke(
        vararg variables: Pair<String, String>,
        times: List<Int> = listOf(812),
        options: List<String> = emptyList(),
        name: String = NAME_TAKEN,
        live: String = "echo 'anikanso: smoke test: the first Chart loaded with 15 titles'",
    ): Result {
        // Starts the app with no display, as xvfb-run would with one.
        executable("bin/xvfb-run", "shift 2\nexec \"$@\"")
        executable("bin/dbus-run-session", "echo session >>\"\$BUSES\"\nshift\nexec \"$@\"")
        executable(
            "AniKanso/bin/AniKanso",
            """
            files=${'$'}(find "${'$'}XDG_DATA_HOME" -type f | wc -l | tr -d ' ')
            echo "$1: ${'$'}files files, ${'$'}JAVA_TOOL_OPTIONS" >>"${'$'}STARTS"
            echo kept >"${'$'}XDG_DATA_HOME/file"
            time=${'$'}(sed -n "$(wc -l <"${'$'}STARTS" | tr -d ' ')p" "${'$'}TIMES")
            $name
            echo "anikanso: smoke test: Home drawn in ${'$'}{time:-${times.last()}} ms"
            if [ "$1" = --smoke-test=live ]; then $live; fi
            """.trimIndent(),
        )
        val timesFile = File(folder.root, "times.txt").apply { writeText(times.joinToString("\n", postfix = "\n")) }
        val script = File(scripts, "desktop-smoke.sh")
        val paths = listOf(File(folder.root, "AniKanso"), File(folder.root, "work")).map { it.invariantSeparatorsPath }
        val command = listOf("sh", script.invariantSeparatorsPath) + options + paths
        val process = ProcessBuilder(command)
            .redirectErrorStream(true)
            .apply {
                // Only what the test sets, not what the machine or the CI run that starts it has.
                environment() -= listOf(
                    "GITHUB_ACTIONS",
                    "SKIP_ON_OUTAGE",
                    "OFFLINE_SAMPLE",
                    "SMOKE_ON_OWN_BUS",
                    "SMOKE_TIMEOUT",
                    "FAIL_OVER_BUDGET",
                )
                environment() += mapOf(
                    "PATH" to File(folder.root, "bin").path + File.pathSeparator + System.getenv("PATH"),
                    "STARTS" to startsFile.invariantSeparatorsPath,
                    "BUSES" to busesFile.invariantSeparatorsPath,
                    "TIMES" to timesFile.invariantSeparatorsPath,
                    "GITHUB_STEP_SUMMARY" to summaryFile.invariantSeparatorsPath,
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

    private val summaryFile get() = File(folder.root, "summary.md")

    /** The five starts that send no request, each with no file of an earlier one and with the AOT cache required. */
    private val offlineStarts = List(5) { "--smoke-test: 0 files, -XX:AOTMode=on" }

    /** Has a line for each D-Bus session the script started. */
    private val busesFile get() = File(folder.root, "buses.txt")

    /** Each start of the app: its argument, how many files of an earlier one it found, and the JVM's options. */
    private fun starts(): List<String> = if (startsFile.exists()) startsFile.readLines() else emptyList()

    private class Result(val code: Int, val output: String)
}

private const val NAME_TAKEN = "echo 'anikanso: smoke test: took dev.vlamikx.anikanso on the session bus'"
