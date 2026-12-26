// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.buildlogic

import org.junit.Rule
import org.junit.rules.TemporaryFolder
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

    private val smoke by lazy { StandInSmoke(folder.root) }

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

        val result = runSmoke()

        assertEquals(0, result.code, result.output)
        assertContains(result.output, "::warning::AniList isn't answering (HTTP 503)")
        assertEquals(emptyList(), smoke.calls())
    }

    @Test
    fun `the smoke test fails in an outage when skipping is off`() {
        aniList.answer(503, "")

        val result = runSmoke("SKIP_ON_OUTAGE" to "false")

        assertEquals(1, result.code, result.output)
        assertContains(result.output, "[AF-RELEASE-05] AniList isn't answering")
        assertEquals(emptyList(), smoke.calls())
    }

    @Test
    fun `the smoke test runs a failing flow twice when AniList answers`() {
        aniList.answer(200, MEDIA)

        val result = runSmoke()

        assertEquals(1, result.code, result.output)
        assertContains(result.output, "[AF-RELEASE-05] the minified release app failed the smoke flow (attempts: 2)")
        assertEquals(2, smoke.flowsRun())
        assertEquals(1, aniList.requests)
    }

    @Test
    fun `the smoke test of the Offline sample never asks AniList`() {
        aniList.answer(503, "")

        val result = runSmoke("OFFLINE_SAMPLE" to "true")

        assertEquals(0, aniList.requests)
        assertEquals(2, smoke.flowsRun(), result.output)
    }

    private fun assertSkips(reason: String) {
        val result = probe("GITHUB_ACTIONS" to "true")
        assertEquals(SKIP, result.code, result.output)
        assertContains(result.output, "::warning::AniList isn't answering ($reason")
        assertContains(result.output, "so the live test was skipped")
    }

    private fun probe(vararg variables: Pair<String, String>) =
        runCiScript(listOf("probe-anilist.sh"), aniListVariables + variables)

    private fun runSmoke(vararg variables: Pair<String, String>) =
        smoke.run(*(aniListVariables + variables).toList().toTypedArray())

    private val aniListVariables get() = mapOf("ANILIST_URL" to aniList.url, "PROBE_TIMEOUT_SECONDS" to "3")

    private companion object {
        const val RUN = 0
        const val FAIL = 1
        const val SKIP = 75
        const val MEDIA = """{"data":{"Media":{"id":1}}}"""
        const val DISABLED =
            """{"errors":[{"message":"The AniList API has been temporarily disabled.","status":403}]}"""
    }
}
