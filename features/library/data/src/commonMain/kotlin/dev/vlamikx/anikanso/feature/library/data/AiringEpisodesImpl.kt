// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.data

import dev.vlamikx.anikanso.core.common.DispatcherProvider
import dev.vlamikx.anikanso.core.database.AppDatabase
import dev.vlamikx.anikanso.core.database.LibraryEpisodeRow
import dev.vlamikx.anikanso.core.database.optionValues
import dev.vlamikx.anikanso.core.database.toCard
import dev.vlamikx.anikanso.feature.library.api.AiringEpisodes
import dev.vlamikx.anikanso.feature.library.api.LibraryEpisode
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map

/** Reads what [AiringSyncStep] stored. */
@ContributesBinding(AppScope::class)
@Inject
internal class AiringEpisodesImpl(database: AppDatabase, dispatchers: DispatcherProvider) : AiringEpisodes {

    private val schedule = database.airingScheduleDao()

    @OptIn(ExperimentalCoroutinesApi::class) // `flatMapLatest`.
    override val episodes: Flow<List<LibraryEpisode>> =
        database.viewerDao().optionValues().map { it.displayAdultContent }.distinctUntilChanged()
            .flatMapLatest { showAdult -> schedule.libraryEpisodes(showAdult) }
            .map { rows -> rows.map { it.toLibraryEpisode() } }
            .distinctUntilChanged()
            .flowOn(dispatchers.default)
}

private fun LibraryEpisodeRow.toLibraryEpisode(): LibraryEpisode {
    val card = media.toCard()
    return LibraryEpisode(
        mediaId = card.id,
        episode = airing.episode,
        airingAt = airing.airingAt,
        status = entry.status,
        progress = entry.progress,
        title = card.title,
        episodes = card.episodes,
        cover = card.cover,
        isAdult = card.isAdult,
    )
}
