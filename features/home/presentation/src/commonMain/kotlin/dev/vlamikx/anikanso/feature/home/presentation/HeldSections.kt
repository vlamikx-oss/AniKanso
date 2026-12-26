// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.home.presentation

import dev.vlamikx.anikanso.feature.home.domain.HomeEntry
import dev.vlamikx.anikanso.feature.home.domain.HomeLibrary
import dev.vlamikx.anikanso.feature.home.domain.HomeRepository
import dev.vlamikx.anikanso.feature.home.domain.HomeSection
import dev.vlamikx.anikanso.feature.home.domain.sections
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.transform
import kotlinx.coroutines.flow.update

/**
 * The sections of Home, whose rows hold still until the next visit or refresh: they follow their entries, and keep their
 * sections and places. So nothing moves away from under a finger. While Home is off screen they follow the Library, so that
 * the next visit starts with what is right by then. One belongs to one screen.
 */
@Inject
internal class HeldSections(private val repository: HomeRepository) {

    private val reading = MutableStateFlow(Reading(count = 0, isHeld = true))

    /** Null until the Library has been fetched once. */
    @OptIn(ExperimentalCoroutinesApi::class) // `flatMapLatest`.
    val rows: Flow<SectionRows?> = reading.flatMapLatest { if (it.isHeld) heldRows() else followingRows() }

    /** Picks and orders the rows anew. */
    fun readAnew() = reading.update { it.copy(count = it.count + 1) }

    /** Home came back on screen: holds the rows still, as they are now. */
    fun hold() = reading.update { Reading(it.count + 1, isHeld = true) }

    /** Home went off screen: lets the rows go where they belong. */
    fun letGo() = reading.update { it.copy(isHeld = false) }

    private fun followingRows(): Flow<SectionRows?> = repository.library().map { library ->
        library?.let { SectionRows(it, it.sections()) }
    }

    /** The rows as they are now, held from then on. While there is none, nothing can move, so a new one shows at once. */
    @OptIn(ExperimentalCoroutinesApi::class) // `flatMapLatest`.
    private fun heldRows(): Flow<SectionRows?> {
        val held = MutableStateFlow(emptyMap<HomeSection, List<Int>>())
        return held.flatMapLatest { places ->
            repository.library(places.values.flatten().toSet()).transform { library ->
                if (library == null) {
                    emit(null)
                } else if (places.isEmpty()) {
                    val sections = library.sections()
                    emit(SectionRows(library, sections))
                    held.value = sections.mapValues { (_, rows) -> rows.map { it.media.id } }
                } else {
                    val byMedia = library.entries.associateBy { it.media.id }
                    val sections = places
                        .mapValues { (_, mediaIds) -> mediaIds.mapNotNull { byMedia[it] } }
                        .filterValues { it.isNotEmpty() }
                    // The last one was removed from the Library.
                    if (sections.isEmpty()) held.value = emptyMap() else emit(SectionRows(library, sections))
                }
            }
        }
    }
}

/** Each [count] is a reading of its own. */
private data class Reading(val count: Int, val isHeld: Boolean)

/** The rows of Home by their section, none of which is empty, and the [library] they are from. */
internal data class SectionRows(val library: HomeLibrary, val sections: Map<HomeSection, List<HomeEntry>>)
