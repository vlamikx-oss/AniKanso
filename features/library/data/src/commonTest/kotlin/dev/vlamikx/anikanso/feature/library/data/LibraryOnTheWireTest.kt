// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.data

import com.apollographql.apollo.ApolloClient
import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.common.BuildInfo
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.network.AniListThrottle
import dev.vlamikx.anikanso.core.network.IgnoredReports
import dev.vlamikx.anikanso.core.network.NetworkBindings
import dev.vlamikx.anikanso.core.network.TokenSource
import dev.vlamikx.anikanso.core.testing.ScriptedAnswer
import dev.vlamikx.anikanso.core.testing.ScriptedHttpEngine
import dev.vlamikx.anikanso.core.testing.TestDispatcherProvider
import dev.vlamikx.anikanso.core.testing.testClock
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestResult
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertIs

/** What the app's own client sends for the Library, and what it reads from AniList's JSON. */
class LibraryOnTheWireTest {

    @Test
    fun aChunkIsAskedForWithItsNumberAndReadFromAniListsJson() = wireTest {
        engine.enqueue(ScriptedAnswer(body = """{"data":{"MediaListCollection":$ONE_ENTRY}}"""))

        val chunk = remote.chunk(viewerId = 7, MediaType.MANGA, chunk = 3).getOrThrow()

        val sent = engine.requests.single().body
        assertContains(sent, """"variables":{"userId":7,"type":"MANGA","chunk":3}""")
        assertContains(sent, "perChunk: 500, forceSingleCompletedList: true")
        val entry = chunk.entries.single()
        assertEquals(setOf("Rainy evenings"), entry.customLists)
        assertEquals(listOf("Story" to 8.5, "Audio" to 7.0), entry.entry.advancedScores.toList())
        assertEquals(true, chunk.hasNext)
    }

    @Test
    fun theMissingEntriesAreAskedForByTheirMedia() = wireTest {
        engine.enqueue(ScriptedAnswer(body = """{"data":{"Page":{"mediaList":[]}}}"""))

        assertEquals(FoundEntries(emptyList(), emptySet()), remote.entriesOf(7, mediaIds = listOf(4, 5)).getOrThrow())

        assertContains(engine.requests.single().body, """"variables":{"userId":7,"mediaIds":[4,5]}""")
    }

    @Test
    fun aPageIsOfBothTypesTheLastChangedFirst() = wireTest {
        engine.enqueue(
            ScriptedAnswer(body = """{"data":{"Page":{"pageInfo":{"hasNextPage":true},"mediaList":[]}}}"""),
        )

        assertEquals(LibraryPage(emptyList(), hasNext = true), remote.page(viewerId = 7, page = 2).getOrThrow())

        val sent = engine.requests.single().body
        assertContains(sent, """"variables":{"userId":7,"page":2}""")
        assertContains(sent, "perPage: 50")
        assertContains(sent, "mediaList(userId: ${'$'}userId, sort: [UPDATED_TIME_DESC])")
    }

    /** AniList would leave the private entries out for a Guest, and the app would delete them. */
    @Test
    fun nothingIsAskedOnceTheSessionLapsed() = wireTest {
        token = null

        assertIs<AppError.TokenRefused>(remote.chunk(7, MediaType.ANIME, chunk = 1).exceptionOrNull())
        assertIs<AppError.TokenRefused>(remote.entriesOf(7, mediaIds = listOf(4)).exceptionOrNull())
        assertIs<AppError.TokenRefused>(remote.page(7, page = 1).exceptionOrNull())

        assertEquals(emptyList(), engine.requests)
    }

    /** The app's AniList client over a scripted server, with [token]. */
    private class Wire(scope: TestScope) : TokenSource {
        var token: String? = "secret"

        private val clock = scope.testClock()
        private val dispatchers = TestDispatcherProvider(StandardTestDispatcher(scope.testScheduler))
        private val config = NetworkBindings.provideNetworkConfig(
            BuildInfo(
                debug = false,
                offlineSample = false,
                aniListClientId = "1",
                versionName = "0.1.0",
                versionCode = 1000,
            ),
        )

        val engine = ScriptedHttpEngine(clock)
        private val client: ApolloClient = NetworkBindings
            .provideApolloClient(
                config,
                AniListThrottle(clock, dispatchers),
                tokens = this,
                IgnoredReports,
                dispatchers,
            )
            .newBuilder()
            .httpEngine(engine)
            .build()
        val remote = ApolloLibraryRemoteDataSource(client)

        override suspend fun current(): String? = token

        override suspend fun reportRefused(token: String) = Unit

        override suspend fun refresh(): String? = null
    }

    private fun wireTest(test: suspend Wire.() -> Unit): TestResult = runTest { Wire(this).test() }
}

/** A chunk with one entry, with its two JSON objects as AniList sends them. */
private const val ONE_ENTRY = """{"hasNextChunk":true,"lists":[{"entries":[{"__typename":"MediaList","id":9,"mediaId":1,
"status":"CURRENT","score":85,"progress":3,"progressVolumes":null,"repeat":0,"priority":0,"private":false,"notes":null,
"hiddenFromStatusLists":false,"customLists":{"Rainy evenings":true,"Watch with Mum":false},
"advancedScores":{"Story":8.5,"Audio":7},"startedAt":{"year":2026,"month":null,"day":null},
"completedAt":{"year":null,"month":null,"day":null},"createdAt":0,"updatedAt":1768500000,"media":{"__typename":"Media",
"synonyms":[],"id":1,"type":"MANGA","format":"MANGA","status":"RELEASING","isAdult":false,
"title":{"romaji":"Title","english":null,"native":null},"coverImage":null,"episodes":null,"chapters":null,
"volumes":null,"startDate":null,"weightedScore":null,"genres":[],"nextAiringEpisode":null}}]}]}"""
