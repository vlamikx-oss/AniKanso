// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.home.presentation

import dev.vlamikx.anikanso.core.common.TimeZoneProvider
import dev.vlamikx.anikanso.feature.home.domain.ComingEpisode
import dev.vlamikx.anikanso.feature.home.domain.HomeEntry
import dev.vlamikx.anikanso.feature.home.domain.HomeLibrary
import dev.vlamikx.anikanso.feature.home.domain.HomeRepository
import dev.vlamikx.anikanso.feature.home.domain.HomeRules
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.transform
import kotlinx.coroutines.flow.update
import kotlin.time.Clock

/**
 * Continue, whose rows hold still until the next visit or refresh: they follow their entries, and keep their places. So
 * nothing moves away from under a finger. One belongs to one screen.
 */
@Inject
internal class HeldContinue(private val repository: HomeRepository, clock: Clock, timeZone: TimeZoneProvider) {

    private val rules = HomeRules(clock, timeZone)

    /** Counts the times that the rows were to be read anew. */
    private val readings = MutableStateFlow(0)

    /** Null until the Library has been fetched once. */
    @OptIn(ExperimentalCoroutinesApi::class) // `flatMapLatest`.
    val rows: Flow<ContinueRows?> = readings.flatMapLatest { heldRows() }

    /** Picks and orders the rows anew. */
    fun readAnew() = readings.update { it + 1 }

    /** What to wait for while there is nothing to continue. */
    fun nextEpisode(library: HomeLibrary): ComingEpisode? = rules.nextEpisode(library)

    /** The rows as they are now, held from then on. While there is none, nothing can move, so a new one shows at once. */
    @OptIn(ExperimentalCoroutinesApi::class) // `flatMapLatest`.
    private fun heldRows(): Flow<ContinueRows?> {
        val held = MutableStateFlow(emptyList<Int>())
        return held.flatMapLatest { mediaIds ->
            repository.library(mediaIds.toSet()).transform { library ->
                if (library == null) {
                    emit(null)
                } else if (mediaIds.isEmpty()) {
                    val rows = rules.continued(library)
                    emit(ContinueRows(library, rows))
                    held.value = rows.map { it.media.id }
                } else {
                    val byMedia = library.entries.associateBy { it.media.id }
                    val rows = mediaIds.mapNotNull { byMedia[it] }
                    // The last one was removed from the Library.
                    if (rows.isEmpty()) held.value = emptyList() else emit(ContinueRows(library, rows))
                }
            }
        }
    }
}

/** The [rows] of Continue, and the [library] they are from. */
internal data class ContinueRows(val library: HomeLibrary, val rows: List<HomeEntry>)
