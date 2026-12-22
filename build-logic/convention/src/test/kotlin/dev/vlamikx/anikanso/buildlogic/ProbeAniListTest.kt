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
import kotlin.test.assertTrue

/**
 * `scripts/ci/probe-anilist.sh` against a stand-in for AniList, and `scripts/ci/android-smoke.sh`, which asks it first,
 * with stand-ins for the device's tools too (ADR-0060).
 */
class ProbeAniListTest {
    @get:Rule
    val aniList = StandInAniList()

    @get:Rule
    val folder = TemporaryFolder()

    private val scripts =
        File(checkNotNull(System.getProperty("anikanso.ciScripts")) { "Run through Gradle's test task." })

    @Test
    fun `an answer lets the live test run`() {
        aniList.answer(200, MEDIA)

        assertEquals(RUN, probe().code)
        assertEquals(1, aniList.requests)
    }

    @Test
    fun `every kind of outage skips the live test with a warning`() {
        aniList.answer(null)
        assertSkips(reason = "")
        for (status in listOf(500, 503, 524)) {
            aniList.answer(status, "<html>")
            assertSkips("HTTP $status")
        }
        aniList.answer(403, DISABLED)
        assertSkips("HTTP 403")
        aniList.stop()
        assertSkips(reason = "")
    }

    @Test
    fun `an outage fails when skipping is off`() {
        aniList.answer(503, "")

        val result = probe("SKIP_ON_OUTAGE" to "false")

        assertEquals(FAIL, result.code)
        assertContains(result.output, "AniList isn't answering (HTTP 503), and skipping is off")
        assertFalse("::warning::" in result.output)
    }

    @Test
    fun `a 429 waits out Retry-After and asks once more`() {
        aniList.answer(StandInAniList.Answer(429, "", retryAfter = "2"), StandInAniList.Answer(200, MEDIA))
        val start = System.nanoTime()

        val result = probe()

        assertEquals(RUN, result.code)
        assertEquals(2, aniList.requests)
        assertTrue(System.nanoTime() - start >= 2_000_000_000, "It asked again before Retry-After was over.")
    }

    @Test
    fun `a second 429, or one that asks for a very long wait, counts as an outage`() {
        aniList.answer(429, "")
        assertSkips("HTTP 429 twice")
        assertEquals(2, aniList.requests)

        aniList.answer(StandInAniList.Answer(429, "", retryAfter = "86400"))
        assertSkips("HTTP 429, retry after 86400 s")
        assertEquals(1, aniList.requests)
    }

    @Test
    fun `any other answer lets the live test find out what is wrong`() {
        aniList.answer(403, "<html>Blocked</html>")
        assertEquals(RUN, probe().code)

        aniList.answer(400, """{"errors":[{"message":"Syntax error"}]}""")
        assertEquals(RUN, probe().code)

        // Only a 403 says that the API is disabled.
        aniList.answer(400, DISABLED)
        assertEquals(RUN, probe().code)
    }

    @Test
    fun `the smoke test passes in an outage without touching the device`() {
        aniList.answer(503, "")

        val result = smoke()

        assertEquals(0, result.code, result.output)
        assertContains(result.output, "::warning::AniList isn't answering (HTTP 503)")
        assertEquals(emptyList(), toolCalls())
    }

    @Test
    fun `the smoke test fails in an outage when skipping is off`() {
        aniList.answer(503, "")

        val result = smoke("SKIP_ON_OUTAGE" to "false")

        assertEquals(1, result.code, result.output)
        assertContains(result.output, "[AF-RELEASE-05] AniList isn't answering")
        assertEquals(emptyList(), toolCalls())
    }

    @Test
    fun `the smoke test runs a failing flow twice when AniList answers`() {
        aniList.answer(200, MEDIA)

        val result = smoke()

        assertEquals(1, result.code, result.output)
        assertContains(result.output, "[AF-RELEASE-05] the minified release app failed the smoke flow (attempts: 2)")
        assertEquals(2, toolCalls().count { it.startsWith("maestro") })
        assertEquals(1, aniList.requests)
    }

    @Test
    fun `the smoke test of the Offline sample never asks AniList`() {
        aniList.answer(503, "")

        val result = smoke("OFFLINE_SAMPLE" to "true")

        assertEquals(0, aniList.requests)
        assertEquals(2, toolCalls().count { it.startsWith("maestro") }, result.output)
    }

    private fun assertSkips(reason: String) {
        val result = probe("GITHUB_ACTIONS" to "true")
        assertEquals(SKIP, result.code, result.output)
        assertContains(result.output, "::warning::AniList isn't answering ($reason")
        assertContains(result.output, "so the live test was skipped")
    }

    private fun probe(vararg variables: Pair<String, String>) = run(listOf("probe-anilist.sh"), *variables)

    /** The smoke test of an empty APK. Its device tools only note that they were called, and the flow always fails. */
    private fun smoke(vararg variables: Pair<String, String>): Result {
        val tools = File(folder.root, "bin").apply { mkdirs() }
        for ((tool, code) in mapOf("adb" to 0, "apksigner" to 0, "keytool" to 0, "maestro" to 1)) {
            File(tools, tool).apply {
                writeText("#!/bin/sh\necho \"$tool $*\" >>\"\$TOOL_CALLS\"\nexit $code\n")
                setExecutable(true)
            }
        }
        val apks = File(folder.root, "apk").apply { mkdirs() }
        File(apks, "output-metadata.json").writeText("""{ "elements": [ { "outputFile": "app.apk" } ] }""")
        File(apks, "app.apk").writeText("")
        val work = File(folder.root, "work")
        return run(
            listOf("android-smoke.sh", apks.invariantSeparatorsPath, "mapping.txt", work.invariantSeparatorsPath),
            "PATH" to tools.path + File.pathSeparator + System.getenv("PATH"),
            "TOOL_CALLS" to calls.invariantSeparatorsPath,
            "GITHUB_ACTIONS" to "true",
            *variables,
        )
    }

    private val calls get() = File(folder.root, "calls.txt")

    private fun toolCalls(): List<String> = if (calls.exists()) calls.readLines() else emptyList()

    private class Result(val code: Int, val output: String)

    private fun run(command: List<String>, vararg variables: Pair<String, String>): Result {
        val script = File(scripts, command.first()).invariantSeparatorsPath
        val process = ProcessBuilder(listOf("sh", script) + command.drop(1)).redirectErrorStream(true).apply {
            // Only what the test sets, not what the machine or the CI run that starts it has.
            environment() -= listOf("GITHUB_ACTIONS", "SKIP_ON_OUTAGE", "SMOKE_ATTEMPTS", "ANDROID_SERIAL")
            environment() += mapOf("ANILIST_URL" to aniList.url, "PROBE_TIMEOUT_SECONDS" to "3") + variables
        }.start()
        val output = process.inputStream.bufferedReader().readText()
        return Result(process.waitFor(), output)
    }

    private companion object {
        const val RUN = 0
        const val FAIL = 1
        const val SKIP = 75
        const val MEDIA = """{"data":{"Media":{"id":1}}}"""
        const val DISABLED =
            """{"errors":[{"message":"The AniList API has been temporarily disabled.","status":403}]}"""
    }
}
