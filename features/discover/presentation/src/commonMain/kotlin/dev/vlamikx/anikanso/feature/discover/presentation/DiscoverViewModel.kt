// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.discover.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.vlamikx.anikanso.core.common.Cached
import dev.vlamikx.anikanso.core.common.TimeZoneProvider
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.SearchType
import dev.vlamikx.anikanso.core.ui.LoadFailure
import dev.vlamikx.anikanso.core.ui.mvi.ContractViewModel
import dev.vlamikx.anikanso.feature.discover.domain.DiscoverRepository
import dev.vlamikx.anikanso.feature.discover.domain.LandingRow
import dev.vlamikx.anikanso.feature.discover.domain.RowTitles
import dev.vlamikx.anikanso.feature.discover.domain.currentSeason
import dev.vlamikx.anikanso.feature.discover.domain.season
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.time.Clock

/** Discover's landing. A row asks [repository] for its titles when it comes on screen, and follows them from then on. */
@ContributesIntoMap(AppScope::class, binding = binding<ViewModel>())
@ViewModelKey
@Inject
internal class DiscoverViewModel(
    private val repository: DiscoverRepository,
    private val clock: Clock,
    private val timeZone: TimeZoneProvider,
    private val library: DiscoverLibrary,
) : ContractViewModel<DiscoverState, DiscoverEvent, DiscoverSideEffect>(DiscoverState()) {

    /** What the rows of both types show, so that those of the other one are there at once when the switch goes back. */
    private val contents = mutableMapOf<LandingRow, KeptContent>()

    /** Whether adult media are shown. Until that has been read, they aren't. */
    private var showAdult = false

    private var onScreen = emptySet<LandingRow>()

    private val loads = mutableMapOf<LandingRow, Job>()

    /** The rows a request is running for. Another one would only ask the same again. */
    private val fetching = mutableSetOf<LandingRow>()

    /** The rows that the refresh someone asked for still waits for, and why one of them failed. */
    private val awaited = mutableSetOf<LandingRow>()
    private var refreshFailure: Throwable? = null

    init {
        viewModelScope.launch { library.shown.collect { updateState { copy(library = it) } } }
        viewModelScope.launch { repository.shownType.collect(::showType) }
        viewModelScope.launch {
            repository.showAdult.collect { shown ->
                showAdult = shown
                showRows()
            }
        }
    }

    override fun processEvent(event: DiscoverEvent) {
        when (event) {
            is MediaMenuEvent.EditEntryClicked -> emitSideEffect(OpenEditEntry(event.mediaId))

            is MediaMenuEvent.AddToPlanningClicked -> library.addToPlanning(event.mediaId, event.title)

            is DiscoverEvent.MediaClicked -> emitSideEffect(DiscoverSideEffect.OpenMedia(event.mediaId))

            is DiscoverEvent.TypePicked -> pick(event.type)

            DiscoverEvent.SearchClicked ->
                emitSideEffect(DiscoverSideEffect.OpenSearch(currentState.type.toSearchType()))

            is DiscoverEvent.RowsOnScreen -> {
                val arrived = event.rows - onScreen
                onScreen = event.rows
                arrived.forEach { load(it, refresh = false) }
            }

            // What failed isn't stored, so it is fetched either way, except a list that came back empty.
            is DiscoverEvent.Retry -> load(event.row, refresh = true)

            DiscoverEvent.Refresh -> {
                awaited += onScreen
                onScreen.forEach { load(it, refresh = true) }
                updateState { copy(refreshing = awaited.isNotEmpty()) }
            }

            is DiscoverEvent.SeeAllClicked -> emitSideEffect(event.row.wholeList())
        }
    }

    /** Opens what this row is the start of: a Chart, or the Season it shows today. */
    private fun LandingRow.wholeList(): DiscoverSideEffect {
        val season = season(currentSeason(clock, timeZone))
        return if (season == null) {
            DiscoverSideEffect.OpenChart(checkNotNull(chart))
        } else {
            DiscoverSideEffect.OpenSeason(season)
        }
    }

    private fun pick(type: MediaType) {
        viewModelScope.launch {
            repository.setShownType(type).onFailure { logger.w(it) { "The shown type couldn't be kept." } }
        }
    }

    /** Shows the rows of [type]. Those of the other one stop following their lists, which could make them fetch. */
    private fun showType(type: MediaType) {
        if (type == currentState.type) return
        loads.values.forEach(Job::cancel)
        loads.clear()
        fetching.clear()
        awaited.clear()
        refreshFailure = null
        updateState { copy(type = type, rows = rowsOf(type), refreshing = false) }
        // Only when the switch went back before the screen showed anything else: it has no change to report then.
        onScreen.filter { it.type == type }.forEach { load(it, refresh = false) }
    }

    private fun rowsOf(type: MediaType) = LandingRow.of(type).map { ShownRow(it, contentOf(it)) }.toImmutableList()

    /** A list with adult media in it is gone at once when they are turned off. The one without them takes its place. */
    private fun contentOf(row: LandingRow): RowContent =
        contents[row]?.takeIf { showAdult || !it.withAdult }?.content ?: RowContent.Loading

    private fun showRows() = updateState { copy(rows = type?.let(::rowsOf) ?: rows) }

    private fun load(row: LandingRow, refresh: Boolean) {
        if (row in fetching) return
        // Otherwise the row says whether it fetches once it has read Room. A refresh before then starts it over.
        if (refresh) fetching += row
        loads[row]?.cancel()
        loads[row] = viewModelScope.launch {
            repository.row(row, refresh).collect { titles -> show(row, titles) }
        }
    }

    private fun show(row: LandingRow, titles: Cached<RowTitles>) {
        contents[row] = KeptContent(titles.toContent(), withAdult = titles is Cached.Content && titles.value.withAdult)
        showRows()

        val running = titles is Cached.Loading || (titles is Cached.Content && titles.refreshing)
        if (running) {
            fetching += row
            return
        }
        fetching -= row
        if (awaited.remove(row)) {
            // A row with nothing to show says itself why it failed.
            val shown = titles as? Cached.Content
            finishRefresh(shown?.takeIf { it.value.media.isNotEmpty() }?.failure)
        }
    }

    /** One of the awaited rows is done. The last one ends the refresh, which says once that it failed. */
    private fun finishRefresh(failure: Throwable?) {
        refreshFailure = refreshFailure ?: failure
        if (awaited.isNotEmpty()) return
        updateState { copy(refreshing = false) }
        refreshFailure?.let {
            logger.w(it) { "Refreshing the rows failed." }
            emitSideEffect(DiscoverSideEffect.RefreshFailed(LoadFailure.of(it)))
        }
        refreshFailure = null
    }
}

/** What a row showed last, and whether that is from the list with adult media in it. */
private class KeptContent(val content: RowContent, val withAdult: Boolean)

/** Before the type has been read, it is as if nobody had ever picked one. */
internal fun MediaType?.toSearchType(): SearchType = when (this) {
    MediaType.ANIME, null -> SearchType.ANIME
    MediaType.MANGA -> SearchType.MANGA
}

private fun Cached<RowTitles>.toContent(): RowContent = when (this) {
    Cached.Loading -> RowContent.Loading

    is Cached.Failed -> RowContent.Failed(LoadFailure.of(failure))

    // No list of a row is ever empty, so AniList's answer was broken, and it says nothing worth keeping.
    is Cached.Content if value.media.isEmpty() -> when {
        refreshing -> RowContent.Loading
        else -> RowContent.Failed(failure?.let(LoadFailure::of) ?: LoadFailure.Other)
    }

    is Cached.Content -> RowContent.Loaded(value.media.toImmutableList(), value.titleLanguage)
}
