// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.profile.data

import dev.vlamikx.anikanso.core.database.CountedEntry
import dev.vlamikx.anikanso.core.model.MediaFormat
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.feature.profile.domain.StatsGroup
import kotlin.test.Test
import kotlin.test.assertEquals

/** Two watched series, and what else of the Library AniList leaves out of its groups. */
class SingleTitleGroupsTest {

    private val series = entry(MediaListStatus.CURRENT)
    private val droppedMovie = entry(MediaListStatus.DROPPED, MediaFormat.MOVIE, episodes = 1, scoreRaw = 40)
    private val stats = stats(animeTitles = 3)

    @Test
    fun theGroupsOfOneTitleAreAdded() {
        val library = listOf(series, series, droppedMovie, entry(MediaListStatus.PLANNING))

        val anime = stats.withSingleTitles(library).anime

        val alone = StatsGroup(Unit, titles = 1, meanScore = 40.0, amount = 0)
        assertEquals(
            stats.anime.copy(
                statuses = listOf(
                    group(MediaListStatus.CURRENT),
                    alone.of(MediaListStatus.DROPPED),
                    alone.of(MediaListStatus.PLANNING).copy(meanScore = 0.0),
                ),
                formats = listOf(group(MediaFormat.TV), alone.of(MediaFormat.MOVIE)),
                lengths = listOf(group("7-16"), alone.of("1")),
            ),
            anime,
        )
    }

    @Test
    fun aSingleMangaHasTheChaptersOfEveryTimeItWasRead() {
        val read = entry(MediaListStatus.COMPLETED, MediaFormat.MANGA).copy(
            type = MediaType.MANGA,
            episodes = null,
            chapters = 141,
            progress = 141,
            rewatches = 1,
        )
        val one = stats.copy(manga = NoStats.copy(titles = 1))

        val manga = one.withSingleTitles(listOf(read)).manga

        val group = StatsGroup(Unit, titles = 1, meanScore = 0.0, amount = 282)
        assertEquals(listOf(group.of(MediaListStatus.COMPLETED)), manga.statuses)
        assertEquals(listOf(group.of(MediaFormat.MANGA)), manga.formats)
        assertEquals(listOf(group.of("101-200")), manga.lengths)
    }

    @Test
    fun aLibraryThatIsNewerThanTheStatsAddsNothingBeyondTheTotal() {
        val all = stats(animeTitles = 2)

        assertEquals(all, all.withSingleTitles(listOf(series, droppedMovie)))
    }

    @Test
    fun severalTitlesOfAMissingGroupAreNotGuessed() {
        assertEquals(stats, stats.withSingleTitles(listOf(series, droppedMovie, droppedMovie)))
    }

    @Test
    fun aTitleOfUnknownFormatAndLengthHasNoGroupForThem() {
        val anime = stats.withSingleTitles(listOf(droppedMovie.copy(format = null, episodes = null))).anime

        assertEquals(stats.anime.formats, anime.formats)
        assertEquals(stats.anime.lengths, anime.lengths)
        assertEquals(2, anime.statuses.size)
    }

    private fun entry(
        status: MediaListStatus,
        format: MediaFormat = MediaFormat.TV,
        episodes: Int = 12,
        scoreRaw: Int = 0,
    ) = CountedEntry(
        type = MediaType.ANIME,
        status = status,
        format = format,
        episodes = episodes,
        chapters = null,
        scoreRaw = scoreRaw,
        progress = 1,
        rewatches = 0,
    )

    private fun <Key> StatsGroup<Unit>.of(key: Key) = StatsGroup(key, titles, meanScore, amount)
}
