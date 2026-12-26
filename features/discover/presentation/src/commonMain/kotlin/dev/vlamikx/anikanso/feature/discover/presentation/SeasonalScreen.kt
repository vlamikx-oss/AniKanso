// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.discover.presentation

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.plus
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.paging.LoadState
import androidx.paging.LoadStates
import androidx.paging.PagingData
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import dev.vlamikx.anikanso.core.designsystem.component.ControlHint
import dev.vlamikx.anikanso.core.designsystem.component.FilterLabel
import dev.vlamikx.anikanso.core.designsystem.component.FilterRow
import dev.vlamikx.anikanso.core.designsystem.component.ScreenScaffold
import dev.vlamikx.anikanso.core.designsystem.component.SingleChoiceFilter
import dev.vlamikx.anikanso.core.designsystem.component.StateMessage
import dev.vlamikx.anikanso.core.designsystem.icon.AppIcons
import dev.vlamikx.anikanso.core.designsystem.motion.Swapping
import dev.vlamikx.anikanso.core.designsystem.preview.AniKansoPreview
import dev.vlamikx.anikanso.core.designsystem.preview.FormFactorPreviews
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.model.ListLayout
import dev.vlamikx.anikanso.core.model.MediaFormat
import dev.vlamikx.anikanso.core.model.MediaSeason
import dev.vlamikx.anikanso.core.model.Season
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.core.ui.BackButton
import dev.vlamikx.anikanso.core.ui.media.inWords
import dev.vlamikx.anikanso.core.ui.media.label
import dev.vlamikx.anikanso.feature.discover.domain.OLDEST_SEASON_YEAR
import dev.vlamikx.anikanso.feature.discover.domain.RankedTitle
import dev.vlamikx.anikanso.feature.discover.domain.SeasonFormats
import dev.vlamikx.anikanso.feature.discover.domain.SeasonSort
import dev.vlamikx.anikanso.feature.discover.domain.SeasonalChart
import dev.vlamikx.anikanso.feature.discover.presentation.generated.resources.Res
import dev.vlamikx.anikanso.feature.discover.presentation.generated.resources.filter_sort
import dev.vlamikx.anikanso.feature.discover.presentation.generated.resources.next_season
import dev.vlamikx.anikanso.feature.discover.presentation.generated.resources.no_anime_for_season
import dev.vlamikx.anikanso.feature.discover.presentation.generated.resources.no_anime_for_season_line
import dev.vlamikx.anikanso.feature.discover.presentation.generated.resources.previous_season
import dev.vlamikx.anikanso.feature.discover.presentation.generated.resources.shown_season
import dev.vlamikx.anikanso.feature.discover.presentation.generated.resources.sort_popularity
import dev.vlamikx.anikanso.feature.discover.presentation.generated.resources.sort_score
import dev.vlamikx.anikanso.feature.discover.presentation.generated.resources.sort_start_date
import dev.vlamikx.anikanso.feature.discover.presentation.generated.resources.sort_title
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.flowOf
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * The anime of one Season, in as many columns as fit. The top bar steps from Season to Season or jumps to any, and the
 * chips under it pick the formats and the sort. Pulling down or Ctrl+R fetches the titles again from their start.
 */
// `TopAppBar` is experimental in Material 3. Every opt-in is allowed where an API needs it (ADR-0014).
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SeasonalScreen(
    titles: LazyPagingItems<RankedTitle>,
    state: SeasonalState,
    onEvent: (SeasonalEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    var picking by rememberSaveable { mutableStateOf(false) }
    ScreenScaffold(
        modifier = modifier.testTag(TestTags.SEASONAL_SCREEN),
        topBar = {
            TopAppBar(
                title = { SeasonBar(state, onEvent, onPick = { picking = true }) },
                navigationIcon = { BackButton(onClick = { onEvent(SeasonalEvent.BackClicked) }) },
            )
        },
    ) { contentPadding ->
        val direction = LocalLayoutDirection.current
        val spacing = AniKansoTheme.spacing
        Column(Modifier.fillMaxSize()) {
            FormatAndSortRow(
                chart = state.chart,
                onEvent = onEvent,
                contentPadding = PaddingValues(
                    start = contentPadding.calculateStartPadding(direction),
                    end = contentPadding.calculateEndPadding(direction),
                ) + PaddingValues(horizontal = spacing.medium),
            )
            // Another chart starts at its top. By its text, which is the same after Android ended the app: a hash of enums
            // isn't, and where the list was scrolled to is kept under it.
            key(state.chart.toString()) {
                ChartContent(
                    titles = titles,
                    grid = ChartGrid(
                        look = state.look,
                        refreshing = state.refreshing,
                        margin = PaddingValues(
                            start = spacing.medium,
                            top = spacing.small,
                            end = spacing.medium,
                            bottom = spacing.medium,
                        ),
                        library = state.library,
                    ),
                    actions = ChartActions(
                        onRefresh = { onEvent(SeasonalEvent.Refresh) },
                        onOpenMedia = { onEvent(SeasonalEvent.MediaClicked(it)) },
                        onMenu = onEvent,
                    ),
                    contentPadding = contentPadding,
                    whenEmpty = { NoAnime(state.chart, contentPadding) },
                )
            }
        }
    }
    if (picking) {
        SeasonDialog(
            shown = state.chart.season,
            newestYear = state.newestYear,
            onPick = { season ->
                picking = false
                onEvent(SeasonalEvent.SeasonPicked(season))
            },
            onDismiss = { picking = false },
        )
    }
}

/** An arrow to the Season before, the shown one, which opens the dialog to pick any, and an arrow to the one after. */
@Composable
private fun SeasonBar(state: SeasonalState, onEvent: (SeasonalEvent) -> Unit, onPick: () -> Unit) {
    val shown = state.chart.season.inWords()
    val label = remember { FocusRequester() }
    Row(verticalAlignment = Alignment.CenterVertically) {
        StepButton(
            icon = AppIcons.Previous,
            hint = stringResource(Res.string.previous_season),
            enabled = state.previous != null,
            onClick = {
                // The arrow is disabled at the oldest Season, and would take the keyboard's place with it.
                if (state.previous == Season(MediaSeason.entries.first(), OLDEST_SEASON_YEAR)) label.requestFocus()
                onEvent(SeasonalEvent.PreviousClicked)
            },
        )
        ControlHint(stringResource(Res.string.shown_season, shown), Modifier.weight(1f, fill = false)) { hint ->
            FilledTonalButton(
                onClick = onPick,
                // The arrows keep the focus, so a screen reader is told where they led.
                modifier = hint
                    .focusRequester(label)
                    .pointerHoverIcon(PointerIcon.Hand)
                    .semantics { liveRegion = LiveRegionMode.Polite },
                contentPadding = PaddingValues(
                    start = AniKansoTheme.spacing.medium,
                    end = AniKansoTheme.spacing.small,
                ),
            ) {
                Swapping(
                    state = shown,
                    modifier = Modifier.weight(1f, fill = false).clearAndSetSemantics {},
                    contentKey = { it },
                ) { season ->
                    Text(
                        text = season,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
                Icon(AppIcons.OpenDropdown.painter(), contentDescription = null, Modifier.size(ButtonDefaults.IconSize))
            }
        }
        StepButton(
            icon = AppIcons.Next,
            hint = stringResource(Res.string.next_season),
            enabled = state.next != null,
            onClick = {
                if (state.next == Season(MediaSeason.entries.last(), state.newestYear)) label.requestFocus()
                onEvent(SeasonalEvent.NextClicked)
            },
        )
    }
}

@Composable
private fun StepButton(icon: AppIcons, hint: String, enabled: Boolean, onClick: () -> Unit) {
    ControlHint(hint) { label ->
        IconButton(onClick = onClick, modifier = label.pointerHoverIcon(PointerIcon.Hand), enabled = enabled) {
            Icon(icon.painter(), contentDescription = null)
        }
    }
}

/** A chip for each format, on or off, and the one that sorts. */
@Composable
private fun FormatAndSortRow(chart: SeasonalChart, onEvent: (SeasonalEvent) -> Unit, contentPadding: PaddingValues) {
    FilterRow(onClear = null, contentPadding = contentPadding) {
        for (format in SeasonFormats) {
            val isOn = format in chart.formats
            FilterChip(
                selected = isOn,
                onClick = { onEvent(SeasonalEvent.FormatToggled(format)) },
                label = { Text(stringResource(format.label), maxLines = 1) },
                modifier = Modifier.pointerHoverIcon(PointerIcon.Hand),
                // Without any format there would be nothing to show.
                enabled = !isOn || chart.formats.size > 1,
            )
        }
        SingleChoiceFilter(
            filter = FilterLabel(
                AppIcons.Sort,
                stringResource(Res.string.filter_sort),
                stringResource(chart.sort.word),
            ),
            options = Sorts,
            selected = chart.sort,
            onSelect = { onEvent(SeasonalEvent.SortPicked(it)) },
            label = { stringResource(it.word) },
        )
    }
}

/** AniList has nothing for the Season. In a list, so that it can be pulled down too. */
@Composable
private fun NoAnime(chart: SeasonalChart, contentPadding: PaddingValues) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = contentPadding) {
        item {
            StateMessage(
                icon = AppIcons.Year,
                title = stringResource(Res.string.no_anime_for_season, chart.season.inWords()),
                modifier = Modifier.fillParentMaxSize(),
                line = stringResource(Res.string.no_anime_for_season_line)
                    .takeIf { chart.formats.size < SeasonFormats.size },
            )
        }
    }
}

private val Sorts = SeasonSort.entries.toImmutableList()

private val SeasonSort.word: StringResource
    get() = when (this) {
        SeasonSort.POPULARITY -> Res.string.sort_popularity
        SeasonSort.SCORE -> Res.string.sort_score
        SeasonSort.START_DATE -> Res.string.sort_start_date
        SeasonSort.TITLE -> Res.string.sort_title
    }

@FormFactorPreviews
@Composable
internal fun SeasonalStandardPreview() {
    SeasonalPreview(ListLayout.Standard)
}

@FormFactorPreviews
@Composable
internal fun SeasonalCompactPreview() {
    SeasonalPreview(ListLayout.Compact)
}

/** The last format that is on can't be turned off. */
@FormFactorPreviews
@Composable
internal fun SeasonalOneFormatPreview() {
    SeasonalPreview(
        ListLayout.Standard,
        PreviewChart.copy(formats = setOf(MediaFormat.TV), sort = SeasonSort.SCORE),
    )
}

/** The newest Season there is, so that there is none to step on to. */
@FormFactorPreviews
@Composable
internal fun SeasonalEmptyPreview() {
    SeasonalPreview(
        ListLayout.Standard,
        SeasonalChart(Season(MediaSeason.FALL, year = 2027)),
        titles = 0,
        append = LoadState.NotLoading(endOfPaginationReached = true),
    )
}

@FormFactorPreviews
@Composable
internal fun SeasonalOneFormatEmptyPreview() {
    SeasonalPreview(
        ListLayout.Standard,
        SeasonalChart(Season(MediaSeason.WINTER, year = 1950), formats = setOf(MediaFormat.OVA)),
        titles = 0,
        append = LoadState.NotLoading(endOfPaginationReached = true),
    )
}

@Composable
private fun SeasonalPreview(
    layout: ListLayout,
    chart: SeasonalChart = PreviewChart,
    titles: Int = PreviewMedia.size,
    append: LoadState = Idle,
) {
    val items = PreviewMedia.take(titles).mapIndexed { index, media -> RankedTitle(rank = index + 1, media) }
    AniKansoPreview {
        SeasonalScreen(
            titles = flowOf(PagingData.from(items, LoadStates(Idle, Idle, append))).collectAsLazyPagingItems(),
            state = SeasonalState(chart, newestYear = 2027, ChartLook(layout, TitleLanguage.ROMAJI)),
            onEvent = {},
        )
    }
}

private val PreviewChart = SeasonalChart(Season(MediaSeason.FALL, year = 2026))

private val Idle = LoadState.NotLoading(endOfPaginationReached = false)
