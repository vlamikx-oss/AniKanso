// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.presentation

import dev.vlamikx.anikanso.core.common.TimeZoneProvider
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.feature.library.domain.LibraryRepository
import dev.vlamikx.anikanso.feature.library.domain.LibrarySearch
import dev.zacsweers.metro.Inject
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.flow.update
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Instant

/** The search over the Library while it is open. It forgets everything once it closes. One belongs to one screen. */
@Inject
internal class OpenLibrarySearch(
    private val repository: LibraryRepository,
    private val clock: Clock,
    private val timeZone: TimeZoneProvider,
) {
    /** What the field and the chips have, or null while the search is closed. */
    private val input = MutableStateFlow<Input?>(null)

    /** The query, once the typing has stopped for a moment. */
    @OptIn(ExperimentalCoroutinesApi::class) // `transformLatest`.
    private val typedQuery: Flow<String> =
        input.map { it?.search?.query.orEmpty() }.distinctUntilChanged().transformLatest { query ->
            if (query.isNotEmpty()) delay(TypingPause)
            emit(query)
        }

    /** What to find, or null while there is nothing to search for: then the tabs show. */
    val searches: Flow<LibrarySearch?> = combine(input.map { it?.search }, typedQuery) { search, typed ->
        // An emptied field doesn't wait.
        search?.copy(query = if (search.query.isEmpty()) "" else typed)?.takeUnless { it.isEmpty }
    }.distinctUntilChanged()

    /** What the open search shows over the Library of the [type], or null while it is closed. */
    @OptIn(ExperimentalCoroutinesApi::class) // `flatMapLatest`.
    fun states(type: Flow<MediaType>): Flow<LibrarySearchState?> {
        val genres = input.map { it != null }.distinctUntilChanged().flatMapLatest { isOpen ->
            if (isOpen) type.distinctUntilChanged().flatMapLatest(repository::genres) else emptyFlow()
        }
        // The field doesn't wait for them.
        return combine(input, genres.onStart { emit(emptyList()) }) { input, found ->
            input?.let { LibrarySearchState(it.openedAt, newestYear(), it.search.filters, found.toImmutableList()) }
        }.distinctUntilChanged()
    }

    fun onEvent(event: LibrarySearchEvent) = when (event) {
        LibrarySearchEvent.Opened -> input.update { it ?: Input(LibrarySearch(), clock.now()) }
        is LibrarySearchEvent.TextChanged -> change { it.copy(query = event.text.toQuery()) }
        is LibrarySearchEvent.FiltersPicked -> change { it.copy(filters = event.filters) }
        LibrarySearchEvent.Cleared -> change { LibrarySearch() }
        LibrarySearchEvent.Closed -> input.value = null
    }

    private fun change(change: (LibrarySearch) -> LibrarySearch) = input.update { it?.copy(search = change(it.search)) }

    /** What is announced for next year is there already. */
    private fun newestYear(): Int = clock.now().toLocalDateTime(timeZone()).year + 1

    private data class Input(val search: LibrarySearch, val openedAt: Instant)
}

/** Without the spaces that make no difference, so that typing one isn't another search. */
private fun String.toQuery(): String = trim().replace(Spaces, " ")

private val Spaces = Regex("\\s+")

private val TypingPause = 150.milliseconds
