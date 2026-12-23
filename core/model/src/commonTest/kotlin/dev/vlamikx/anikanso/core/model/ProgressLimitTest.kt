// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.model

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Instant

class ProgressLimitTest {

    private data class Case(val media: MediaCard, val airedEpisodes: Int?, val expected: Int?)

    @Test
    fun anEntryGoesAsFarAsWhatIsOut() {
        val cases = listOf(
            // An airing anime: the episodes aired so far, up to its total.
            Case(anime(MediaStatus.RELEASING, episodes = 12), airedEpisodes = 9, expected = 9),
            Case(anime(MediaStatus.RELEASING, episodes = null), airedEpisodes = 1180, expected = 1180),
            Case(anime(MediaStatus.RELEASING, episodes = 12), airedEpisodes = null, expected = 12),
            Case(anime(MediaStatus.RELEASING, episodes = null), airedEpisodes = null, expected = null),
            // AniList can count more aired episodes than its total has.
            Case(anime(MediaStatus.RELEASING, episodes = 12), airedEpisodes = 13, expected = 12),
            // Any other anime: its total, whatever aired.
            Case(anime(MediaStatus.FINISHED, episodes = 12), airedEpisodes = 9, expected = 12),
            Case(anime(MediaStatus.HIATUS, episodes = null), airedEpisodes = 9, expected = null),
            // A manga: its total, since AniList doesn't know when chapters come out.
            Case(manga(MediaStatus.FINISHED, chapters = 120), airedEpisodes = null, expected = 120),
            Case(manga(MediaStatus.RELEASING, chapters = null), airedEpisodes = null, expected = null),
        )

        for (case in cases) assertEquals(case.expected, case.media.progressLimit(case.airedEpisodes), "$case")
    }

    @Test
    fun theNewestStoredEpisodeSaysHowManyAiredAndElseTheNextOne() {
        val airing = anime(MediaStatus.RELEASING, episodes = 12)
        val withNext = airing.copy(nextAiringEpisode = AiringEpisode(episode = 9, airingAt = Instant.DISTANT_FUTURE))

        assertEquals(9, withNext.airedEpisodes(newestAired = 9))
        assertEquals(8, withNext.airedEpisodes(newestAired = null))
        assertEquals(0, withNext.copy(nextAiringEpisode = AiringEpisode(1, Instant.DISTANT_FUTURE)).airedEpisodes(null))
        assertEquals(null, airing.airedEpisodes(newestAired = null))
        assertEquals(null, withNext.copy(status = MediaStatus.HIATUS).airedEpisodes(newestAired = 9))
        assertEquals(null, manga(MediaStatus.RELEASING, chapters = null).airedEpisodes(newestAired = 9))
    }

    private fun anime(status: MediaStatus, episodes: Int?) = media(MediaType.ANIME, status, episodes = episodes)

    private fun manga(status: MediaStatus, chapters: Int?) = media(MediaType.MANGA, status, chapters = chapters)

    private fun media(type: MediaType, status: MediaStatus, episodes: Int? = null, chapters: Int? = null) = MediaCard(
        id = 1,
        type = type,
        format = null,
        status = status,
        isAdult = false,
        title = MediaTitle(romaji = "Mushishi", english = null, native = null),
        cover = MediaCover(medium = null, large = null, extraLarge = null, color = null),
        episodes = episodes,
        chapters = chapters,
        volumes = null,
        startYear = null,
        weightedScore = null,
        genres = emptyList(),
        nextAiringEpisode = null,
    )
}
