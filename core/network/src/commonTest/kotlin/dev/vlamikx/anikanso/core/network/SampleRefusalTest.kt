// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.network

import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.testing.ScriptedAnswer
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.currentTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

/** The Offline sample's refusal, `[AF-NET-02]` (ADR-0070). */
@OptIn(ExperimentalCoroutinesApi::class)
class SampleRefusalTest {

    @Test
    fun theSampleRefusesAQueryAndSaysHowToFixIt() = networkTest(offlineSample = true) {
        assertEquals(
            "[AF-NET-02] the Offline sample sent TestQuery to AniList, at the Feature's remote data source. " +
                "Fix: bind the Feature's sample remote data source, as features/AGENTS.md shows. " +
                "Why: docs/adr/0070-offline-sample-on-invented-data.md",
            send("refused").refusal(),
        )
        assertEquals(emptyList(), engine.requests)
    }

    @Test
    fun theSampleRefusesAMutation() = networkTest(offlineSample = true) {
        assertEquals(true, sendMutation("refused").refusal()?.startsWith("[AF-NET-02]"))
        assertEquals(emptyList(), engine.requests)
    }

    @Test
    fun theSampleRefusesARequestToAnimeThemesToo() = networkTest(offlineSample = true) {
        assertEquals(
            true,
            sendToAnimeThemes("refused").refusal()
                ?.startsWith("[AF-NET-02] the Offline sample sent TestQuery to AnimeThemes, at "),
        )
        assertEquals(emptyList(), animeThemesEngine.requests)
    }

    @Test
    fun aRefusalComesBeforeTheThrottle() = networkTest(offlineSample = true) {
        // More than a minute's budget: behind the throttle, the last ones would wait.
        repeat(100) { send("refused $it").refusal() }

        assertEquals(0, scope.currentTime)
    }

    @Test
    fun theLiveAppRefusesNothing() = networkTest {
        engine.enqueue(ScriptedAnswer())

        assertEquals(true, send("sent").await().isSuccess)
        assertEquals(listOf("sent"), sentLabels)
    }

    private suspend fun Deferred<Result<*>>.refusal(): String? =
        assertIs<AppError.Unknown>(await().exceptionOrNull()).cause?.message
}
