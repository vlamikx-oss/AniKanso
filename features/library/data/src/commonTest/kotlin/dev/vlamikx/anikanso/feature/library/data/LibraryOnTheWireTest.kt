// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.data

import com.apollographql.apollo.ApolloClient
import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.common.BuildInfo
import dev.vlamikx.anikanso.core.database.PendingField
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.network.AniListThrottle
import dev.vlamikx.anikanso.core.network.NetworkBindings
import dev.vlamikx.anikanso.core.network.NetworkSignals
import dev.vlamikx.anikanso.core.network.SteadyNetwork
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
import kotlin.test.assertTrue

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

    @Test
    fun aSaveNamesTheEntryAndOnlyTheFieldsThatWereEdited() = wireTest {
        val entry = EditableEntry(
            libraryEntry(mediaId = 4).entry.copy(
                status = MediaListStatus.REPEATING,
                scoreRaw = 0,
                notes = null,
                startedYear = null,
                startedMonth = null,
                completedYear = 2026,
            ),
            customLists = setOf("Second", "First"),
        )
        engine.enqueue(ScriptedAnswer(body = """{"data":{"SaveMediaListEntry":$SAVED_ENTRY}}"""), times = 3)

        val saved = remote.save(EntrySave(entryId = 9, entry, setOf(PendingField.PROGRESS))).getOrThrow()
        assertTrue(remote.save(EntrySave(entryId = null, entry, setOf(PendingField.STATUS))).isSuccess)
        assertTrue(remote.save(EntrySave(entryId = 9, entry, PendingField.entries.toSet())).isSuccess)

        assertEquals(9 to 3, saved.entry.run { entryId to progress })
        assertContains(engine.requests[0].body, """"variables":{"id":9,"progress":3}""")
        assertContains(engine.requests[1].body, """"variables":{"mediaId":4,"status":"REPEATING"}""")
        assertContains(
            engine.requests[2].body,
            """"variables":{"id":9,"status":"REPEATING","scoreRaw":0,"progress":3,"progressVolumes":0,"repeat":0,""" +
                """"private":false,"notes":"","hiddenFromStatusLists":false,"customLists":["First","Second"],""" +
                """"advancedScores":[8.5,0.0],"startedAt":null,""" +
                """"completedAt":{"year":2026,"month":null,"day":null}}""",
        )
    }

    @Test
    fun aDeletionNamesTheEntry() = wireTest {
        engine.enqueue(ScriptedAnswer(body = """{"data":{"DeleteMediaListEntry":{"deleted":true}}}"""))

        assertEquals(Unit, remote.delete(entryId = 9).getOrThrow())

        assertContains(engine.requests.single().body, """"variables":{"id":9}""")
    }

    // The three meanings of an HTTP 400 (ADR-0066)

    @Test
    fun aRefusedTokenIsReportedSoThatTheSessionLapses() = wireTest {
        engine.enqueue(ScriptedAnswer.InvalidToken)

        assertIs<AppError.TokenRefused>(remote.save(progressOf4).exceptionOrNull())

        assertEquals(listOf("secret"), refused)
    }

    @Test
    fun anIdThatIsGoneIsAnEntryDeletedElsewhere() = wireTest {
        val gone = ScriptedAnswer(
            status = 400,
            body = """{"errors":[{"message":"validation","status":400,
                "validation":{"id":["The selected id is invalid."]}}],"data":{"SaveMediaListEntry":null}}""",
        )
        engine.enqueue(gone, times = 2)

        assertIs<AppError.Validation.InvalidId>(remote.save(progressOf4).exceptionOrNull())
        assertIs<AppError.Validation.InvalidId>(remote.delete(entryId = 9).exceptionOrNull())

        assertEquals(emptyList(), refused)
    }

    @Test
    fun anyOtherValidationErrorIsARejectedEdit() = wireTest {
        engine.enqueue(
            ScriptedAnswer(
                status = 400,
                body = """{"errors":[{"message":"validation","status":400,
                    "validation":{"notes":["The notes may not be greater than 6000 characters."]}}],"data":null}""",
            ),
        )

        val error = assertIs<AppError.Validation.Other>(remote.save(progressOf4).exceptionOrNull())

        assertEquals(listOf("The notes may not be greater than 6000 characters."), error.messages)
        assertEquals(emptyList(), refused)
    }

    /** AniList would leave the private entries out for a Guest, and the app would delete them. */
    @Test
    fun nothingIsAskedOnceTheSessionLapsed() = wireTest {
        token = null

        assertIs<AppError.TokenRefused>(remote.chunk(7, MediaType.ANIME, chunk = 1).exceptionOrNull())
        assertIs<AppError.TokenRefused>(remote.entriesOf(7, mediaIds = listOf(4)).exceptionOrNull())
        assertIs<AppError.TokenRefused>(remote.page(7, page = 1).exceptionOrNull())
        assertIs<AppError.TokenRefused>(remote.save(progressOf4).exceptionOrNull())
        assertIs<AppError.TokenRefused>(remote.delete(entryId = 9).exceptionOrNull())

        assertEquals(emptyList(), engine.requests)
    }

    /** The app's AniList client over a scripted server, with [token]. */
    private class Wire(scope: TestScope) : TokenSource {
        var token: String? = "secret"

        /** The tokens that AniList refused. */
        val refused = mutableListOf<String>()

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
                AniListThrottle(clock, dispatchers, SteadyNetwork),
                tokens = this,
                NetworkSignals.None,
                dispatchers,
            )
            .newBuilder()
            .httpEngine(engine)
            .build()
        val remote = ApolloLibraryRemoteDataSource(client)

        override suspend fun current(): String? = token

        override suspend fun reportRefused(token: String) {
            refused += token
        }

        override suspend fun refresh(): String? = null
    }

    private val progressOf4 = EntrySave(
        entryId = 9,
        EditableEntry(libraryEntry(mediaId = 4).entry, emptySet()),
        setOf(PendingField.PROGRESS),
    )

    private fun wireTest(test: suspend Wire.() -> Unit): TestResult = runTest { Wire(this).test() }
}

/** An entry, with its two JSON objects as AniList sends them. */
private const val SAVED_ENTRY = """{"__typename":"MediaList","id":9,"mediaId":1,
"status":"CURRENT","score":85,"progress":3,"progressVolumes":null,"repeat":0,"priority":0,"private":false,"notes":null,
"hiddenFromStatusLists":false,"customLists":{"Rainy evenings":true,"Watch with Mum":false},
"advancedScores":{"Story":8.5,"Audio":7},"startedAt":{"year":2026,"month":null,"day":null},
"completedAt":{"year":null,"month":null,"day":null},"createdAt":0,"updatedAt":1768500000,"media":{"__typename":"Media",
"synonyms":[],"id":1,"type":"MANGA","format":"MANGA","status":"RELEASING","isAdult":false,
"title":{"romaji":"Title","english":null,"native":null},"coverImage":null,"episodes":null,"chapters":null,
"volumes":null,"startDate":null,"weightedScore":null,"genres":[],"nextAiringEpisode":null}}"""

/** A chunk with that entry. */
private const val ONE_ENTRY = """{"hasNextChunk":true,"lists":[{"entries":[$SAVED_ENTRY]}]}"""
