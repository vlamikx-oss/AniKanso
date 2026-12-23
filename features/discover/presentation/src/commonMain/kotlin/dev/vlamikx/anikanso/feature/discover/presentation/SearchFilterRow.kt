// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.discover.presentation

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntSize
import androidx.paging.LoadState
import dev.vlamikx.anikanso.core.designsystem.component.FilterLabel
import dev.vlamikx.anikanso.core.designsystem.component.FilterRow
import dev.vlamikx.anikanso.core.designsystem.component.MultiChoiceFilter
import dev.vlamikx.anikanso.core.designsystem.component.SingleChoiceFilter
import dev.vlamikx.anikanso.core.designsystem.icon.AppIcons
import dev.vlamikx.anikanso.core.designsystem.preview.FormFactorPreviews
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.model.MediaFormat
import dev.vlamikx.anikanso.core.model.MediaStatus
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.SearchType
import dev.vlamikx.anikanso.core.ui.media.label
import dev.vlamikx.anikanso.feature.discover.domain.Country
import dev.vlamikx.anikanso.feature.discover.domain.SearchFilters
import dev.vlamikx.anikanso.feature.discover.domain.SearchResult
import dev.vlamikx.anikanso.feature.discover.domain.SearchSort
import dev.vlamikx.anikanso.feature.discover.domain.formats
import dev.vlamikx.anikanso.feature.discover.presentation.generated.resources.Res
import dev.vlamikx.anikanso.feature.discover.presentation.generated.resources.any
import dev.vlamikx.anikanso.feature.discover.presentation.generated.resources.country_china
import dev.vlamikx.anikanso.feature.discover.presentation.generated.resources.country_japan
import dev.vlamikx.anikanso.feature.discover.presentation.generated.resources.country_south_korea
import dev.vlamikx.anikanso.feature.discover.presentation.generated.resources.country_taiwan
import dev.vlamikx.anikanso.feature.discover.presentation.generated.resources.filter_country
import dev.vlamikx.anikanso.feature.discover.presentation.generated.resources.filter_format
import dev.vlamikx.anikanso.feature.discover.presentation.generated.resources.filter_genres_and_tags
import dev.vlamikx.anikanso.feature.discover.presentation.generated.resources.filter_sort
import dev.vlamikx.anikanso.feature.discover.presentation.generated.resources.filter_status
import dev.vlamikx.anikanso.feature.discover.presentation.generated.resources.filter_values_joined
import dev.vlamikx.anikanso.feature.discover.presentation.generated.resources.sort_newest
import dev.vlamikx.anikanso.feature.discover.presentation.generated.resources.sort_popularity
import dev.vlamikx.anikanso.feature.discover.presentation.generated.resources.sort_relevance
import dev.vlamikx.anikanso.feature.discover.presentation.generated.resources.sort_score
import dev.vlamikx.anikanso.feature.discover.presentation.generated.resources.sort_title
import dev.vlamikx.anikanso.feature.discover.presentation.generated.resources.sort_trending
import kotlinx.collections.immutable.toImmutableList
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * What the results of a search for the media of [type] are sorted and filtered by, one chip each. "Clear" ends the row
 * while a filter is set, and leaves the sort as it is. With [showGenres] it opens scrolled to the genres and tags.
 */
@Composable
internal fun SearchFilterRow(
    type: MediaType,
    state: SearchState,
    onEvent: (SearchEvent) -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
    showGenres: Boolean = false,
) {
    val filters = state.filters
    val pick = { picked: SearchFilters -> onEvent(SearchEvent.FiltersPicked(picked)) }
    FilterRow(
        onClear = if (state.isFiltered) ({ pick(SearchFilters()) }) else null,
        modifier = modifier.testTag(TestTags.SEARCH_FILTERS),
        contentPadding = contentPadding,
    ) {
        // The sort is always one of them, so it always shows its value.
        val sort = state.sort.usedFor(state.query)
        SingleChoiceFilter(
            filter = FilterLabel(AppIcons.Sort, stringResource(Res.string.filter_sort), stringResource(sort.word)),
            options = Sorts,
            selected = sort,
            onSelect = { onEvent(SearchEvent.SortPicked(it)) },
            label = { stringResource(it.word) },
        )
        MultiChoiceFilter(
            filter = FilterLabel(
                AppIcons.Format,
                stringResource(Res.string.filter_format),
                joined(type.formats.filter { it in filters.formats }) { stringResource(it.label) },
            ),
            options = type.formats.toImmutableList(),
            selected = filters.formats,
            onApply = { pick(filters.copy(formats = it)) },
            label = { stringResource(it.label) },
        )
        MultiChoiceFilter(
            filter = FilterLabel(
                AppIcons.ReleaseStatus,
                stringResource(Res.string.filter_status),
                joined(Statuses.filter { it in filters.statuses }) { stringResource(it.label) },
            ),
            options = Statuses,
            selected = filters.statuses,
            onApply = { pick(filters.copy(statuses = it)) },
            label = { stringResource(it.label) },
        )
        YearFilter(
            from = filters.fromYear,
            to = filters.toYear,
            newest = state.newestYear,
            onApply = { from, to -> pick(filters.copy(fromYear = from, toYear = to)) },
        )
        GenreAndTagFilter(filters, pick, scrollToIt = showGenres)
        SingleChoiceFilter(
            filter = FilterLabel(
                AppIcons.Country,
                stringResource(Res.string.filter_country),
                filters.country?.let { stringResource(it.word) },
            ),
            options = Countries,
            selected = filters.country,
            onSelect = { pick(filters.copy(country = it)) },
            label = { stringResource(it?.word ?: Res.string.any) },
        )
    }
}

/**
 * The genres and the tags that a title must have. The menu has the picked ones alone, to turn them off again. With
 * [scrollToIt] the row scrolls to it when it opens, but not again when the screen comes back.
 */
@Composable
private fun GenreAndTagFilter(filters: SearchFilters, onPick: (SearchFilters) -> Unit, scrollToIt: Boolean) {
    val place = remember { BringIntoViewRequester() }
    var size by remember { mutableStateOf(IntSize.Zero) }
    val margin = with(LocalDensity.current) { AniKansoTheme.spacing.medium.toPx() }
    var isShown by rememberSaveable { mutableStateOf(!scrollToIt) }
    LaunchedEffect(place) {
        if (isShown) return@LaunchedEffect
        // There is no place to scroll to before the row is laid out.
        withFrameNanos {}
        // With the margin of the row, or the chip would touch the edge.
        place.bringIntoView(Rect(-margin, 0f, size.width + margin, size.height.toFloat()))
        isShown = true
    }
    val picks = filters.genres.map { GenreOrTag(it, isTag = false) } + filters.tags.map { GenreOrTag(it, isTag = true) }
    MultiChoiceFilter(
        filter = FilterLabel(
            AppIcons.GenresAndTags,
            stringResource(Res.string.filter_genres_and_tags),
            joined(picks) { it.name },
        ),
        options = picks.toImmutableList(),
        selected = picks.toSet(),
        onApply = { kept ->
            val (tags, genres) = kept.partition { it.isTag }
            onPick(filters.copy(genres = genres.names(), tags = tags.names()))
        },
        label = { it.name },
        modifier = Modifier.bringIntoViewRequester(place).onSizeChanged { size = it },
    )
}

/** A genre and a tag may share a name. */
private data class GenreOrTag(val name: String, val isTag: Boolean)

private fun List<GenreOrTag>.names(): Set<String> = mapTo(mutableSetOf()) { it.name }

/** All of [values] in words, or null when there is none. */
@Composable
private fun <T> joined(values: List<T>, word: @Composable (T) -> String): String? =
    values.map { word(it) }.reduceOrNull { all, next -> stringResource(Res.string.filter_values_joined, all, next) }

private val Sorts = SearchSort.entries.toImmutableList()
private val Statuses = MediaStatus.entries.toImmutableList()

/** Null is any of them. */
private val Countries = (listOf(null) + Country.entries).toImmutableList()

private val SearchSort.word: StringResource
    get() = when (this) {
        SearchSort.RELEVANCE -> Res.string.sort_relevance
        SearchSort.POPULARITY -> Res.string.sort_popularity
        SearchSort.SCORE -> Res.string.sort_score
        SearchSort.TRENDING -> Res.string.sort_trending
        SearchSort.NEWEST -> Res.string.sort_newest
        SearchSort.TITLE -> Res.string.sort_title
    }

private val Country.word: StringResource
    get() = when (this) {
        Country.JAPAN -> Res.string.country_japan
        Country.SOUTH_KOREA -> Res.string.country_south_korea
        Country.CHINA -> Res.string.country_china
        Country.TAIWAN -> Res.string.country_taiwan
    }

/** Without a query: the filters alone find these. */
@FormFactorPreviews
@Composable
internal fun SearchFilteredPreview() {
    SearchPreview(
        SearchType.ANIME,
        query = "",
        PreviewMedia.mapIndexed { index, media -> SearchResult.Media(index, media) },
        filters = PreviewFilters,
        // As from the link to a genre, and without a cursor that blinks.
        focusField = false,
    )
}

@FormFactorPreviews
@Composable
internal fun SearchFilteredEmptyPreview() {
    SearchPreview(
        SearchType.ANIME,
        query = "zzzz",
        append = LoadState.NotLoading(endOfPaginationReached = true),
        filters = PreviewFilters,
    )
}

private val PreviewFilters =
    SearchFilters(formats = setOf(MediaFormat.TV), fromYear = 2010, toYear = 2019, genres = setOf("Slice of Life"))
