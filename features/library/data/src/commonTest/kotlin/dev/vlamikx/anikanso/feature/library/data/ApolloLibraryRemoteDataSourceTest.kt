// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.data

import com.apollographql.apollo.ApolloClient
import com.apollographql.apollo.annotations.ApolloExperimental
import com.apollographql.apollo.testing.QueueTestNetworkTransport
import com.apollographql.apollo.testing.enqueueTestNetworkError
import com.apollographql.apollo.testing.enqueueTestResponse
import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.database.AiringScheduleEntity
import dev.vlamikx.anikanso.core.database.PendingField
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.network.graphql.fragment.MediaCardFields
import dev.vlamikx.anikanso.core.network.graphql.type.MediaFormat
import dev.vlamikx.anikanso.core.network.graphql.type.MediaListStatus
import dev.vlamikx.anikanso.core.network.graphql.type.MediaStatus
import dev.vlamikx.anikanso.core.testing.TestStart
import dev.vlamikx.anikanso.feature.library.data.graphql.AiringEpisodesQuery
import dev.vlamikx.anikanso.feature.library.data.graphql.DeleteLibraryEntryMutation
import dev.vlamikx.anikanso.feature.library.data.graphql.LibraryChunkQuery
import dev.vlamikx.anikanso.feature.library.data.graphql.LibraryEntriesOfQuery
import dev.vlamikx.anikanso.feature.library.data.graphql.LibraryMediaQuery
import dev.vlamikx.anikanso.feature.library.data.graphql.LibraryPageQuery
import dev.vlamikx.anikanso.feature.library.data.graphql.SaveLibraryEntryMutation
import dev.vlamikx.anikanso.feature.library.data.graphql.fragment.LibraryEntryFields
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.time.Duration.Companion.days
import dev.vlamikx.anikanso.core.network.graphql.type.MediaType as RemoteMediaType

/** What the Feature makes of AniList's answers, which Apollo's test transport gives (ADR-0078). */
// Apollo's test transport is experimental. Every opt-in is allowed where an API needs it (ADR-0014).
@OptIn(ApolloExperimental::class)
class ApolloLibraryRemoteDataSourceTest {

    private val client = ApolloClient.Builder().networkTransport(QueueTestNetworkTransport()).build()
    private val remote = ApolloLibraryRemoteDataSource(client)

    @Test
    fun givesTheEntriesOfEveryListAndWhetherThereAreMore() = runTest {
        answerChunk(listOf(listOf(remoteEntry), null, listOf(null, remoteEntry)), hasNext = true)

        assertEquals(
            LibraryChunk(listOf(expectedEntry, expectedEntry), hasNext = true),
            remote.chunk(viewerId = 7, MediaType.ANIME, chunk = 1).getOrThrow(),
        )

        answerChunk(emptyList(), hasNext = null)

        assertEquals(
            LibraryChunk(emptyList(), hasNext = false),
            remote.chunk(viewerId = 7, MediaType.ANIME, chunk = 1).getOrThrow(),
        )
    }

    @Test
    fun theSectionsKeepTheirOrder() = runTest {
        answerChunk(listOf(listOf(remoteEntry)))

        val entry = remote.chunk(viewerId = 7, MediaType.ANIME, chunk = 1).getOrThrow().entries.single().entry

        assertEquals(listOf("Story" to 8.5, "Audio" to 0.0), entry.advancedScores.toList())
    }

    @Test
    fun whatAniListLeavesOutIsAsItIsOnANewEntry() = runTest {
        val bare = remoteEntry.copy(
            score = null,
            progress = null,
            progressVolumes = null,
            repeat = null,
            priority = null,
            `private` = null,
            hiddenFromStatusLists = null,
            // What it has once they are cleared.
            notes = "",
            // What AniList sends for a Viewer without any.
            customLists = null,
            advancedScores = emptyList<Any>(),
            startedAt = null,
            createdAt = 0,
            updatedAt = null,
        )
        answerChunk(listOf(listOf(bare)))

        val entry = remote.chunk(viewerId = 7, MediaType.ANIME, chunk = 1).getOrThrow().entries.single()

        assertEquals(
            expectedEntry.copy(
                entry = expectedEntry.entry.copy(
                    scoreRaw = 0,
                    progress = 0,
                    advancedScores = emptyMap(),
                    startedYear = null,
                    startedMonth = null,
                    createdAt = null,
                    updatedAt = null,
                ),
                customLists = emptySet(),
            ),
            entry,
        )
    }

    @Test
    fun anEntryTheAppCantReadIsLeftOutButStillThere() = runTest {
        val newStatus = remoteEntry.copy(mediaId = 2, status = MediaListStatus.UNKNOWN__)
        val noMedia = remoteEntry.copy(mediaId = 3, media = null)
        answerEntriesOf(listOf(remoteEntry, newStatus, noMedia))

        assertEquals(
            FoundEntries(listOf(expectedEntry), mediaIds = setOf(1, 2, 3)),
            remote.entriesOf(viewerId = 7, mediaIds = listOf(1, 2, 3, 4)).getOrThrow(),
        )
    }

    @Test
    fun aPageGivesTheEntriesTheAppCanReadAndWhetherThereAreMore() = runTest {
        val newStatus = remoteEntry.copy(mediaId = 2, status = MediaListStatus.UNKNOWN__)
        for (hasNext in listOf(true, false)) {
            answerPage(listOf(remoteEntry, newStatus), hasNext)

            assertEquals(
                LibraryPage(listOf(expectedEntry), hasNext),
                remote.page(viewerId = 7, page = 1).getOrThrow(),
            )
        }
    }

    @Test
    fun aPageThatLacksAnEntryOrWhetherThereAreMoreIsAFailure() = runTest {
        answerPage(entries = null, hasNext = false)
        answerPage(listOf(remoteEntry, null), hasNext = false)
        answerPage(listOf(remoteEntry), hasNext = null)
        client.enqueueTestResponse(pageQuery, LibraryPageQuery.Data(Page = null))

        repeat(4) { assertIs<AppError.Unknown>(remote.page(viewerId = 7, page = 1).exceptionOrNull()) }
    }

    @Test
    fun aPartOfTheAnswerThatIsMissingIsAFailureAndNotAnEmptyLibrary() = runTest {
        for (data in listOf(chunkData(lists = null), LibraryChunkQuery.Data(MediaListCollection = null))) {
            client.enqueueTestResponse(chunkQuery, data)
            assertIs<AppError.Unknown>(remote.chunk(viewerId = 7, MediaType.ANIME, chunk = 1).exceptionOrNull())
        }
        for (entries in listOf(null, listOf(remoteEntry, null))) {
            answerEntriesOf(entries)
            assertIs<AppError.Unknown>(remote.entriesOf(viewerId = 7, mediaIds = listOf(1, 2)).exceptionOrNull())
        }
    }

    @Test
    fun aSaveGivesTheEntryAsAniListHasItNow() = runTest {
        answerSave(SaveLibraryEntryMutation.SaveMediaListEntry("MediaList", remoteEntry))

        assertEquals(expectedEntry, remote.save(save).getOrThrow())

        answerSave(null)
        assertIs<AppError.Unknown>(remote.save(save).exceptionOrNull())
    }

    @Test
    fun aDeletionThatAniListDoesNotConfirmIsAFailure() = runTest {
        answerDelete(deleted = true)
        assertEquals(Unit, remote.delete(entryId = 9).getOrThrow())

        for (deleted in listOf(false, null)) {
            answerDelete(deleted)
            assertIs<AppError.Unknown>(remote.delete(entryId = 9).exceptionOrNull())
        }
    }

    @Test
    fun aMediaIsGivenAsACardAndOneThatIsMissingIsAFailure() = runTest {
        val query = LibraryMediaQuery(id = 1)
        val card = checkNotNull(remoteEntry.media).mediaCardFields
        client.enqueueTestResponse(query, LibraryMediaQuery.Data(LibraryMediaQuery.Media("Media", card)))
        assertEquals(expectedEntry.media, remote.media(mediaId = 1).getOrThrow())

        client.enqueueTestResponse(query, LibraryMediaQuery.Data(Media = null))
        assertIs<AppError.Unknown>(remote.media(mediaId = 1).exceptionOrNull())
    }

    @Test
    fun givesTheEpisodesAndAsksWithoutTheEnds() = runTest {
        val query = AiringEpisodesQuery(
            mediaIds = listOf(1, 2),
            after = TestStart.epochSeconds.toInt() - 1,
            before = (TestStart + 7.days).epochSeconds.toInt(),
            page = 2,
        )
        suspend fun ask() = remote.airing(listOf(1, 2), from = TestStart, until = TestStart + 7.days, page = 2)
        fun answer(episodes: List<AiringEpisodesQuery.AiringSchedule?>?, hasNext: Boolean?) =
            client.enqueueTestResponse(
                query,
                AiringEpisodesQuery.Data(AiringEpisodesQuery.Page(AiringEpisodesQuery.PageInfo(hasNext), episodes)),
            )
        val airingAt = TestStart.epochSeconds.toInt()
        val episode = AiringEpisodesQuery.AiringSchedule(mediaId = 1, episode = 5, airingAt)
        answer(listOf(episode), hasNext = true)

        val page = ask().getOrThrow()

        assertEquals(AiringPage(listOf(AiringScheduleEntity(1, 5, TestStart)), hasNext = true), page)

        // Each lacks something, and would pass for a shorter schedule.
        for ((episodes, hasNext) in listOf(null to false, listOf(episode, null) to false, listOf(episode) to null)) {
            answer(episodes, hasNext)
            assertIs<AppError.Unknown>(ask().exceptionOrNull())
        }

        client.enqueueTestNetworkError()
        assertIs<AppError.Network>(ask().exceptionOrNull())
    }

    @Test
    fun failsWithAnAppError() = runTest {
        client.enqueueTestNetworkError()
        assertIs<AppError.Network>(remote.chunk(viewerId = 7, MediaType.MANGA, chunk = 1).exceptionOrNull())

        client.enqueueTestNetworkError()
        assertIs<AppError.Network>(remote.entriesOf(viewerId = 7, mediaIds = listOf(1)).exceptionOrNull())

        client.enqueueTestNetworkError()
        assertIs<AppError.Network>(remote.page(viewerId = 7, page = 1).exceptionOrNull())

        client.enqueueTestNetworkError()
        assertIs<AppError.Network>(remote.save(save).exceptionOrNull())

        client.enqueueTestNetworkError()
        assertIs<AppError.Network>(remote.delete(entryId = 9).exceptionOrNull())
    }

    private val chunkQuery = LibraryChunkQuery(userId = 7, type = RemoteMediaType.ANIME, chunk = 1)

    private fun answerChunk(lists: List<List<LibraryEntryFields?>?>, hasNext: Boolean? = false) =
        client.enqueueTestResponse(chunkQuery, chunkData(lists, hasNext))

    private fun chunkData(lists: List<List<LibraryEntryFields?>?>?, hasNext: Boolean? = false) = LibraryChunkQuery.Data(
        LibraryChunkQuery.MediaListCollection(
            hasNextChunk = hasNext,
            lists = lists?.map { entries ->
                LibraryChunkQuery.List(
                    entries?.map { entry ->
                        entry?.let { LibraryChunkQuery.Entry("MediaList", it) }
                    },
                )
            },
        ),
    )

    private fun answerEntriesOf(entries: List<LibraryEntryFields?>?) = client.enqueueTestResponse(
        LibraryEntriesOfQuery(userId = 7, mediaIds = listOf(1)),
        LibraryEntriesOfQuery.Data(
            LibraryEntriesOfQuery.Page(
                entries?.map { entry -> entry?.let { LibraryEntriesOfQuery.MediaList("MediaList", it) } },
            ),
        ),
    )

    private val pageQuery = LibraryPageQuery(userId = 7, page = 1)

    private fun answerPage(entries: List<LibraryEntryFields?>?, hasNext: Boolean?) = client.enqueueTestResponse(
        pageQuery,
        LibraryPageQuery.Data(
            LibraryPageQuery.Page(
                pageInfo = LibraryPageQuery.PageInfo(hasNext),
                mediaList = entries?.map { entry -> entry?.let { LibraryPageQuery.MediaList("MediaList", it) } },
            ),
        ),
    )

    private fun answerSave(entry: SaveLibraryEntryMutation.SaveMediaListEntry?) =
        client.enqueueTestResponse(SaveLibraryEntryMutation(), SaveLibraryEntryMutation.Data(entry))

    private fun answerDelete(deleted: Boolean?) = client.enqueueTestResponse(
        DeleteLibraryEntryMutation(id = 9),
        DeleteLibraryEntryMutation.Data(DeleteLibraryEntryMutation.DeleteMediaListEntry(deleted)),
    )

    private val expectedEntry = libraryEntry(mediaId = 1, customLists = setOf("First"))

    private val save =
        with(expectedEntry) {
            EntrySave(entry.entryId, EditableEntry(entry, customLists), setOf(PendingField.PROGRESS))
        }

    /** [expectedEntry] in AniList's own words. */
    private val remoteEntry = with(expectedEntry) {
        LibraryEntryFields(
            id = checkNotNull(entry.entryId),
            mediaId = 1,
            status = MediaListStatus.CURRENT,
            score = 85.0,
            progress = 3,
            progressVolumes = 0,
            repeat = 0,
            priority = 0,
            `private` = false,
            notes = null,
            hiddenFromStatusLists = false,
            customLists = mapOf("First" to true, "Second" to false),
            // AniList sends a whole number without its fraction.
            advancedScores = mapOf("Story" to 8.5, "Audio" to 0),
            startedAt = LibraryEntryFields.StartedAt(year = 2026, month = 1, day = null),
            completedAt = LibraryEntryFields.CompletedAt(year = null, month = null, day = null),
            createdAt = TestStart.epochSeconds.toInt(),
            updatedAt = TestStart.epochSeconds.toInt(),
            media = LibraryEntryFields.Media(
                __typename = "Media",
                synonyms = listOf("Pocket Monsters", null),
                mediaCardFields = MediaCardFields(
                    id = 1,
                    type = RemoteMediaType.ANIME,
                    format = MediaFormat.TV,
                    status = MediaStatus.RELEASING,
                    isAdult = false,
                    title = MediaCardFields.Title(romaji = "Pokémon 1", english = null, native = "ポケモン"),
                    coverImage = MediaCardFields.CoverImage("m", "l", "xl", "#e49335"),
                    episodes = 12,
                    chapters = null,
                    volumes = null,
                    startDate = MediaCardFields.StartDate(year = 1997),
                    weightedScore = 80,
                    genres = listOf("Action", "Drama"),
                    nextAiringEpisode = null,
                ),
            ),
        )
    }
}
