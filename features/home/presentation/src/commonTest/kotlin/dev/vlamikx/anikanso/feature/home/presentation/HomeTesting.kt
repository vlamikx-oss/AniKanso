// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.home.presentation

import dev.vlamikx.anikanso.core.model.MediaCard
import dev.vlamikx.anikanso.core.model.MediaCover
import dev.vlamikx.anikanso.core.model.MediaFormat
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.MediaTitle
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.ScoreFormat
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.core.model.isInProgress
import dev.vlamikx.anikanso.core.testing.TestStart
import dev.vlamikx.anikanso.feature.home.domain.HomeEntry
import dev.vlamikx.anikanso.feature.home.domain.HomeLibrary
import dev.vlamikx.anikanso.feature.home.domain.HomeRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlin.time.Duration.Companion.hours

/** Has the whole Library in [entries], or null before the first full fetch. */
internal class FakeHomeRepository : HomeRepository {

    val entries = MutableStateFlow<List<HomeEntry>?>(null)

    override fun library(held: Set<Int>): Flow<HomeLibrary?> = entries.map { all ->
        all?.let {
            HomeLibrary(
                isEmpty = all.isEmpty(),
                entries = all.filter { entry -> entry.status.isInProgress || entry.media.id in held },
                titleLanguage = TitleLanguage.ENGLISH,
                scoreFormat = ScoreFormat.POINT_5,
            )
        }
    }
}

/** An anime of 12 episodes being watched, of which the one with the lowest [id] was changed last. */
internal fun homeEntry(id: Int) = HomeEntry(
    media = MediaCard(
        id = id,
        type = MediaType.ANIME,
        format = MediaFormat.TV,
        status = null,
        isAdult = false,
        title = MediaTitle(romaji = "Title $id", english = null, native = null),
        cover = MediaCover(medium = null, large = null, extraLarge = null, color = null),
        episodes = 12,
        chapters = null,
        volumes = null,
        startYear = null,
        weightedScore = null,
        genres = emptyList(),
        nextAiringEpisode = null,
    ),
    status = MediaListStatus.CURRENT,
    progress = 3,
    scoreRaw = 60,
    airedEpisodes = null,
    updatedAt = TestStart - id.hours,
    editedAt = null,
)
