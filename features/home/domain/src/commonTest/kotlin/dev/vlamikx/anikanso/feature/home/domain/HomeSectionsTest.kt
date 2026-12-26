// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.home.domain

import dev.vlamikx.anikanso.core.model.AiringEpisode
import dev.vlamikx.anikanso.core.model.MediaCard
import dev.vlamikx.anikanso.core.model.MediaCover
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.MediaStatus
import dev.vlamikx.anikanso.core.model.MediaTitle
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.ScoreFormat
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.core.testing.TestStart
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes

class HomeSectionsTest {

    @Test
    fun onlyWhatIsWatchedOrReadIsInASection() {
        for (status in MediaListStatus.entries) {
            for ((type, section) in listOf(
                MediaType.ANIME to HomeSection.ContinueWatching,
                MediaType.MANGA to HomeSection.ContinueReading,
            )) {
                val inProgress = status == MediaListStatus.CURRENT || status == MediaListStatus.REPEATING
                assertEquals(
                    section.takeIf {
                        inProgress
                    },
                    sectionOf(entry(type = type).copy(status = status)),
                    "$status $type",
                )
            }
        }
    }

    @Test
    fun anEntryIsInTheOneSectionThatSaysWhatToDoWithIt() {
        val airing = entry(status = MediaStatus.RELEASING, total = 12)
        val finished = entry(status = MediaStatus.FINISHED, total = 12)
        val manga = entry(type = MediaType.MANGA, status = MediaStatus.RELEASING, total = 120)
        val cases = listOf(
            // An airing anime goes by the episodes aired so far.
            Triple("airing, one behind", airing.copy(progress = 6, airedEpisodes = 7), HomeSection.NewEpisodes),
            Triple("airing, at the aired count", airing.copy(progress = 7, airedEpisodes = 7), HomeSection.Airing),
            Triple("airing, past the aired count", airing.copy(progress = 8, airedEpisodes = 7), HomeSection.Airing),
            Triple("airing, before its premiere", airing.copy(progress = 0, airedEpisodes = 0), HomeSection.Airing),
            Triple(
                "airing, aired count unknown",
                airing.copy(progress = 7, airedEpisodes = null),
                HomeSection.ContinueWatching,
            ),
            // Everything else goes by the total.
            Triple("finished, one behind", finished.copy(progress = 11), HomeSection.ContinueWatching),
            Triple("finished, at the total", finished.copy(progress = 12), null),
            Triple("finished, total unknown", entry(total = null).copy(progress = 500), HomeSection.ContinueWatching),
            Triple("manga, one behind", manga.copy(progress = 119), HomeSection.ContinueReading),
            Triple("manga, at the total", manga.copy(progress = 120), null),
            Triple(
                "manga, total unknown",
                entry(type = MediaType.MANGA, total = null).copy(progress = 500),
                HomeSection.ContinueReading,
            ),
        )
        for ((name, entry, section) in cases) {
            for (status in listOf(MediaListStatus.CURRENT, MediaListStatus.REPEATING)) {
                assertEquals(section, sectionOf(entry.copy(status = status)), "$name, $status")
            }
        }
    }

    @Test
    fun theSectionsAreInOrderAndNoneIsEmpty() {
        val reading = entry(id = 1, type = MediaType.MANGA)
        val airing = entry(id = 2, status = MediaStatus.RELEASING).copy(airedEpisodes = 3)
        val withNew = entry(id = 3, status = MediaStatus.RELEASING).copy(airedEpisodes = 5)
        val watching = entry(id = 4)

        assertEquals(HomeSection.entries, library(reading, airing, withNew, watching).sections().keys.toList())
        assertEquals(listOf(HomeSection.Airing), library(airing).sections().keys.toList())
        assertEquals(emptyMap(), library().sections())
    }

    @Test
    fun theNextEpisodeComesFirstAmongTheAiring() {
        fun airing(id: Int, next: AiringEpisode?) =
            entry(id = id, status = MediaStatus.RELEASING, next = next).copy(airedEpisodes = 3)

        val order = library(
            airing(id = 1, next = null),
            airing(id = 2, next = AiringEpisode(4, TestStart + 2.days)),
            airing(id = 3, next = AiringEpisode(4, TestStart + 1.hours)),
        ).sections().getValue(HomeSection.Airing).map { it.media.id }

        assertEquals(listOf(3, 2, 1), order)
    }

    @Test
    fun theLastActivityComesFirstWhereverItWas() {
        val order = continued(
            entry(id = 1).copy(updatedAt = null),
            entry(id = 2).copy(updatedAt = TestStart - 3.hours),
            entry(id = 3).copy(updatedAt = TestStart - 1.hours),
            // Edited here since AniList last heard of it.
            entry(id = 4).copy(updatedAt = TestStart - 9.days, editedAt = TestStart - 2.hours),
            // Changed on another device since it was edited here.
            entry(id = 5).copy(updatedAt = TestStart, editedAt = TestStart - 9.days),
            // Added here, so AniList has no time for it.
            entry(id = 6).copy(updatedAt = null, editedAt = TestStart - 30.minutes),
        )

        assertEquals(listOf(5, 6, 3, 4, 2, 1), order)
    }

    @Test
    fun tiesGoByTheShownTitleWhateverItsCase() {
        val order = continued(
            entry(id = 1, title = MediaTitle(romaji = "A", english = "zebra", native = null)),
            entry(id = 2, title = MediaTitle(romaji = "B", english = "Fox", native = null)),
            entry(id = 4, title = MediaTitle(romaji = "C", english = "bear", native = null)),
            entry(id = 3, title = MediaTitle(romaji = "D", english = "Bear", native = null)),
        )

        assertEquals(listOf(3, 4, 2, 1), order)
    }

    private fun continued(vararg entries: HomeEntry): List<Int> =
        library(*entries).sections().getValue(HomeSection.ContinueWatching).map { it.media.id }

    private fun sectionOf(entry: HomeEntry): HomeSection? = library(entry).sections().keys.singleOrNull()

    private fun library(vararg entries: HomeEntry) = HomeLibrary(
        isEmpty = false,
        entries = entries.toList(),
        titleLanguage = TitleLanguage.ENGLISH,
        scoreFormat = ScoreFormat.POINT_10,
    )

    private fun titleOf(id: Int) = MediaTitle(romaji = "Title $id", english = null, native = null)

    private fun entry(
        id: Int = 1,
        type: MediaType = MediaType.ANIME,
        status: MediaStatus = MediaStatus.FINISHED,
        total: Int? = 12,
        title: MediaTitle = titleOf(id),
        next: AiringEpisode? = null,
    ) = HomeEntry(
        media = MediaCard(
            id = id,
            type = type,
            format = null,
            status = status,
            isAdult = false,
            title = title,
            cover = MediaCover(medium = null, large = null, extraLarge = null, color = null),
            episodes = total.takeIf { type == MediaType.ANIME },
            chapters = total.takeIf { type == MediaType.MANGA },
            volumes = null,
            startYear = null,
            weightedScore = null,
            genres = emptyList(),
            nextAiringEpisode = next,
        ),
        status = MediaListStatus.CURRENT,
        progress = 3,
        scoreRaw = 0,
        airedEpisodes = null,
        updatedAt = TestStart,
        editedAt = null,
    )
}
