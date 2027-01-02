// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.home.data

import dev.vlamikx.anikanso.core.common.DispatcherProvider
import dev.vlamikx.anikanso.core.database.AppDatabase
import dev.vlamikx.anikanso.core.database.LibraryEntryWithMedia
import dev.vlamikx.anikanso.core.database.StoredAiring
import dev.vlamikx.anikanso.core.database.optionValues
import dev.vlamikx.anikanso.core.database.storedAiring
import dev.vlamikx.anikanso.core.database.toCard
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.ViewerOptionValues
import dev.vlamikx.anikanso.core.model.isInProgress
import dev.vlamikx.anikanso.feature.home.domain.HomeEntry
import dev.vlamikx.anikanso.feature.home.domain.HomeLibrary
import dev.vlamikx.anikanso.feature.home.domain.HomeRepository
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlin.time.Clock

/** Reads the tables that the Library's Sync fills. */
@ContributesBinding(AppScope::class)
@Inject
internal class HomeRepositoryImpl(
    private val database: AppDatabase,
    private val dispatchers: DispatcherProvider,
    clock: Clock,
) : HomeRepository {

    private val library = database.libraryDao()

    private val airing = database.airingScheduleDao().storedAiring(clock)

    @OptIn(ExperimentalCoroutinesApi::class) // `flatMapLatest`.
    override fun library(held: Set<Int>): Flow<HomeLibrary?> =
        library.sync().map { it != null }.distinctUntilChanged().flatMapLatest { fetchedOnce ->
            if (fetchedOnce) {
                database.viewerDao().optionValues().flatMapLatest { options -> storedLibrary(held, options) }
            } else {
                flowOf(null)
            }
        }.distinctUntilChanged().flowOn(dispatchers.default)

    private fun storedLibrary(held: Set<Int>, options: ViewerOptionValues): Flow<HomeLibrary> {
        val showAdult = options.displayAdultContent
        return library.entriesWithStatusOrOf(InProgress, held, showAdult).combine(airing) { entries, airing ->
            HomeLibrary(
                isEmpty = entries.isEmpty() && !library.hasEntries(showAdult),
                entries = entries.map { it.toHomeEntry(airing) },
                titleLanguage = options.titleLanguage,
                scoreFormat = options.scoreFormat,
            )
        }
    }
}

private val InProgress = MediaListStatus.entries.filter { it.isInProgress }.toSet()

private fun LibraryEntryWithMedia.toHomeEntry(airing: StoredAiring): HomeEntry {
    val card = airing.withNextEpisode(media.toCard())
    return HomeEntry(
        media = card,
        status = entry.status,
        progress = entry.progress,
        scoreRaw = entry.scoreRaw,
        airedEpisodes = airing.airedEpisodes(card),
        updatedAt = entry.updatedAt,
        editedAt = editedAt.maxOrNull(),
    )
}
