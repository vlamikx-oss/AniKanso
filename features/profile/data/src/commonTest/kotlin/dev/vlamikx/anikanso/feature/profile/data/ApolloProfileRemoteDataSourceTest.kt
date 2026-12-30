// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.profile.data

import com.apollographql.apollo.ApolloClient
import com.apollographql.apollo.annotations.ApolloExperimental
import com.apollographql.apollo.testing.QueueTestNetworkTransport
import com.apollographql.apollo.testing.enqueueTestNetworkError
import com.apollographql.apollo.testing.enqueueTestResponse
import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.network.graphql.type.MediaFormat
import dev.vlamikx.anikanso.core.network.graphql.type.MediaListStatus
import dev.vlamikx.anikanso.core.network.graphql.type.ScoreFormat
import dev.vlamikx.anikanso.feature.profile.data.graphql.ViewerStatsQuery
import dev.vlamikx.anikanso.feature.profile.domain.StatsGroup
import dev.vlamikx.anikanso.feature.profile.domain.StatsTag
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import dev.vlamikx.anikanso.core.model.ScoreFormat as ModelScoreFormat

/** What the Feature makes of AniList's answers, which Apollo's test transport gives (ADR-0078). */
// Apollo's test transport is experimental. Every opt-in is allowed where an API needs it (ADR-0014).
@OptIn(ApolloExperimental::class)
class ApolloProfileRemoteDataSourceTest {

    private val client = ApolloClient.Builder().networkTransport(QueueTestNetworkTransport()).build()
    private val remote = ApolloProfileRemoteDataSource(client)

    @Test
    fun givesEveryListOfAnimeWithTheMinutesWatched() = runTest {
        answer(ViewerStatsQuery.Statistics(anime, noManga))

        val expected = stats(animeTitles = 258)
        val animeStats = expected.anime.copy(tags = listOf(group(StatsTag(1, "Tag", isAdult = true))))
        assertEquals(ViewerStats(viewerId = 7, expected.copy(anime = animeStats)), remote.stats().getOrThrow())
    }

    @Test
    fun countsMangaInChaptersRead() = runTest {
        val score = ViewerStatsQuery.Score1(score = 90, count = 3, meanScore = 91.5, chaptersRead = 412)
        answer(ViewerStatsQuery.Statistics(anime, noManga.copy(count = 3, chaptersRead = 412, scores = listOf(score))))

        val manga = remote.stats().getOrThrow().stats.manga

        assertEquals(412, manga.chaptersRead)
        assertEquals(listOf(StatsGroup(90, titles = 3, meanScore = 91.5, amount = 412)), manga.scores)
    }

    @Test
    fun saysInWhichScoreFormatTheScoresWereCounted() = runTest {
        val cases = mapOf(ScoreFormat.POINT_3 to ModelScoreFormat.POINT_3, null to ModelScoreFormat.POINT_10)
        for ((format, expected) in cases) {
            answer(ViewerStatsQuery.Statistics(anime, noManga), format)
            assertEquals(expected, remote.stats().getOrThrow().stats.scoreFormat)
        }
    }

    @Test
    fun leavesOutGroupsWithoutAKeyTheAppKnows() = runTest {
        answer(
            ViewerStatsQuery.Statistics(
                anime.copy(
                    lengths = listOf(null, ViewerStatsQuery.Length(null, 1, 0.0, 0)),
                    formats = listOf(ViewerStatsQuery.Format(MediaFormat.UNKNOWN__, 1, 0.0, 0)),
                    genres = null,
                ),
                noManga,
            ),
        )

        val stats = remote.stats().getOrThrow().stats.anime

        assertEquals(emptyList(), stats.lengths)
        assertEquals(emptyList(), stats.formats)
        assertEquals(emptyList(), stats.genres)
    }

    @Test
    fun anAnswerWithoutTheTotalsIsAFailureAndNotAnEmptyLibrary() = runTest {
        for (statistics in listOf(null, ViewerStatsQuery.Statistics(anime, manga = null))) {
            answer(statistics)
            assertIs<AppError.NotFound>(remote.stats().exceptionOrNull())
        }
    }

    @Test
    fun failsWithAnAppError() = runTest {
        client.enqueueTestNetworkError()

        assertIs<AppError.Network>(remote.stats().exceptionOrNull())
    }

    private fun answer(statistics: ViewerStatsQuery.Statistics?, format: ScoreFormat? = ScoreFormat.POINT_100) =
        client.enqueueTestResponse(
            ViewerStatsQuery(),
            ViewerStatsQuery.Data(
                ViewerStatsQuery.Viewer(
                    id = 7,
                    mediaListOptions = format?.let { ViewerStatsQuery.MediaListOptions(it) },
                    statistics = statistics,
                ),
            ),
        )

    /** The same as [stats] has, in AniList's shape. */
    private val anime = ViewerStatsQuery.Anime(
        count = 258,
        meanScore = 76.41,
        standardDeviation = 14.7,
        minutesWatched = 78_350,
        episodesWatched = 3_152,
        chaptersRead = 0,
        volumesRead = 0,
        scores = listOf(ViewerStatsQuery.Score(85, 2, 80.5, 48)),
        lengths = listOf(ViewerStatsQuery.Length("7-16", 2, 80.5, 48)),
        statuses = listOf(ViewerStatsQuery.Status(MediaListStatus.CURRENT, 2, 80.5, 48)),
        formats = listOf(ViewerStatsQuery.Format(MediaFormat.TV, 2, 80.5, 48)),
        countries = listOf(ViewerStatsQuery.Country("JP", 2, 80.5, 48)),
        releaseYears = listOf(ViewerStatsQuery.ReleaseYear(2020, 2, 80.5, 48)),
        startYears = listOf(ViewerStatsQuery.StartYear(2021, 2, 80.5, 48)),
        genres = listOf(ViewerStatsQuery.Genre("Drama", 2, 80.5, 48)),
        tags = listOf(ViewerStatsQuery.Tag(ViewerStatsQuery.Tag1(1, "Tag", isAdult = true), 2, 80.5, 48)),
        staff = listOf(ViewerStatsQuery.Staff(staff, 2, 80.5, 48)),
        voiceActors = listOf(ViewerStatsQuery.VoiceActor(voiceActor, 2, 80.5, 48)),
        studios = listOf(ViewerStatsQuery.Studio(ViewerStatsQuery.Studio1(4, "Studio"), 2, 80.5, 48)),
    )

    private val staff
        get() = ViewerStatsQuery.Staff1(2, ViewerStatsQuery.Name("Staff"), ViewerStatsQuery.Image("s"))

    private val voiceActor
        get() = ViewerStatsQuery.VoiceActor1(3, ViewerStatsQuery.Name1("Voice"), image = null)

    private val noManga = ViewerStatsQuery.Manga(
        count = 0,
        meanScore = 0.0,
        standardDeviation = 0.0,
        minutesWatched = 0,
        episodesWatched = 0,
        chaptersRead = 0,
        volumesRead = 0,
        scores = emptyList(),
        lengths = emptyList(),
        statuses = emptyList(),
        formats = emptyList(),
        countries = emptyList(),
        releaseYears = emptyList(),
        startYears = emptyList(),
        genres = emptyList(),
        tags = emptyList(),
        staff = emptyList(),
    )
}
