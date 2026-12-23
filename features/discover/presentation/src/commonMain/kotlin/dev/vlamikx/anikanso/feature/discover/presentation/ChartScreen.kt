// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.discover.presentation

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.plus
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.unit.dp
import androidx.paging.LoadState
import androidx.paging.LoadStates
import androidx.paging.PagingData
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemKey
import dev.vlamikx.anikanso.core.designsystem.component.AdaptiveGrid
import dev.vlamikx.anikanso.core.designsystem.component.LoadMoreFailure
import dev.vlamikx.anikanso.core.designsystem.component.ScreenScaffold
import dev.vlamikx.anikanso.core.designsystem.preview.AniKansoPreview
import dev.vlamikx.anikanso.core.designsystem.preview.FormFactorPreviews
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.model.Chart
import dev.vlamikx.anikanso.core.model.ListLayout
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.core.ui.AppShortcuts
import dev.vlamikx.anikanso.core.ui.BackButton
import dev.vlamikx.anikanso.core.ui.KeyboardShortcutAction
import dev.vlamikx.anikanso.core.ui.LoadFailureMessage
import dev.vlamikx.anikanso.core.ui.LoadingMessage
import dev.vlamikx.anikanso.core.ui.LocalAniListCountdown
import dev.vlamikx.anikanso.core.ui.media.CatalogueCard
import dev.vlamikx.anikanso.core.ui.media.CatalogueCardPlaceholder
import dev.vlamikx.anikanso.feature.discover.domain.RankedTitle
import dev.vlamikx.anikanso.feature.discover.presentation.generated.resources.Res
import dev.vlamikx.anikanso.feature.discover.presentation.generated.resources.chart_popular_anime
import dev.vlamikx.anikanso.feature.discover.presentation.generated.resources.chart_popular_manga
import dev.vlamikx.anikanso.feature.discover.presentation.generated.resources.chart_popular_manhwa
import dev.vlamikx.anikanso.feature.discover.presentation.generated.resources.chart_top_100_anime
import dev.vlamikx.anikanso.feature.discover.presentation.generated.resources.chart_top_100_manga
import dev.vlamikx.anikanso.feature.discover.presentation.generated.resources.chart_trending_anime
import dev.vlamikx.anikanso.feature.discover.presentation.generated.resources.chart_trending_manga
import kotlinx.coroutines.flow.flowOf
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** All of a Chart, in as many columns as fit. Pulling down or Ctrl+R fetches it again from its start. */
// `TopAppBar` and `PullToRefreshBox` are experimental in Material 3. Every opt-in is allowed where an API needs it
// (ADR-0014).
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ChartScreen(
    titles: LazyPagingItems<RankedTitle>,
    state: ChartState,
    onEvent: (ChartEvent) -> Unit,
    modifier: Modifier = Modifier,
    snackbarHost: @Composable () -> Unit = {},
) {
    // With no titles the screen itself says that it loads, or why it can't, so there is no refresh to follow.
    val refresh = { if (titles.itemCount > 0) onEvent(ChartEvent.Refresh) else titles.refresh() }
    KeyboardShortcutAction(AppShortcuts.Refresh, refresh)
    ScreenScaffold(
        modifier = modifier.testTag(TestTags.CHART_SCREEN),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(state.chart.title)) },
                navigationIcon = { BackButton(onClick = { onEvent(ChartEvent.BackClicked) }) },
            )
        },
        snackbarHost = snackbarHost,
    ) { contentPadding ->
        PullToRefreshBox(state.refreshing, onRefresh = refresh, modifier = Modifier.fillMaxSize()) {
            // Drawn in the wrong layout first, the list would jump.
            val look = state.look ?: return@PullToRefreshBox
            val gridPadding = contentPadding + PaddingValues(AniKansoTheme.spacing.medium)
            when (val content = titles.loadState.toContent(titles.itemCount)) {
                ChartContent.Loading -> LoadingTitles(look.layout, gridPadding)

                // In a list, so that it can be pulled down too.
                is ChartContent.Failed -> LazyColumn(Modifier.fillMaxSize(), contentPadding = contentPadding) {
                    item { LoadFailureMessage(content.failure, titles::refresh, Modifier.fillParentMaxSize()) }
                }

                is ChartContent.Titles ->
                    Titles(titles, look, ranked = state.chart.length != null, content.end, gridPadding)
            }
        }
    }
}

@Composable
private fun Titles(
    titles: LazyPagingItems<RankedTitle>,
    look: ChartLook,
    ranked: Boolean,
    end: ListEnd,
    contentPadding: PaddingValues,
) {
    AdaptiveGrid(Modifier.fillMaxSize(), contentPadding = contentPadding) {
        // By rank and not by media: a Chart may hold the same media twice.
        items(titles.itemCount, key = titles.itemKey { it.rank }) { index ->
            titles[index]?.let { title ->
                CatalogueCard(
                    media = title.media,
                    titleLanguage = look.titleLanguage,
                    layout = look.layout,
                    modifier = Modifier.testTag(TestTags.CHART_TITLE),
                    rank = title.rank.takeIf { ranked },
                )
            }
        }
        when (end) {
            ListEnd.Nothing -> Unit

            ListEnd.LoadingMore -> item(span = { GridItemSpan(maxLineSpan) }) {
                LoadingMessage(Modifier.heightIn(min = 96.dp))
            }

            ListEnd.LoadMoreFailed -> item(span = { GridItemSpan(maxLineSpan) }) {
                LoadMoreFailure(onRetry = titles::retry)
            }
        }
    }
}

/** Placeholders, or the time left while AniList asks the app to wait. */
@Composable
private fun LoadingTitles(layout: ListLayout, contentPadding: PaddingValues) {
    val wait by LocalAniListCountdown.current.collectAsState(initial = null)
    if (wait != null) {
        LoadingMessage()
    } else {
        AdaptiveGrid(
            // A screen reader hears that something is loading, once.
            modifier = Modifier.fillMaxSize()
                .clearAndSetSemantics { progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate },
            contentPadding = contentPadding,
        ) {
            items(PLACEHOLDERS) { CatalogueCardPlaceholder(layout, Modifier.fillMaxWidth()) }
        }
    }
}

private val Chart.title: StringResource
    get() = when (this) {
        Chart.TRENDING_ANIME -> Res.string.chart_trending_anime
        Chart.TRENDING_MANGA -> Res.string.chart_trending_manga
        Chart.POPULAR_ANIME -> Res.string.chart_popular_anime
        Chart.POPULAR_MANGA -> Res.string.chart_popular_manga
        Chart.POPULAR_MANHWA -> Res.string.chart_popular_manhwa
        Chart.TOP_100_ANIME -> Res.string.chart_top_100_anime
        Chart.TOP_100_MANGA -> Res.string.chart_top_100_manga
    }

/** More than fit in most windows. */
private const val PLACEHOLDERS = 30

@FormFactorPreviews
@Composable
internal fun ChartStandardPreview() {
    ChartPreview(Chart.TRENDING_ANIME, ListLayout.Standard)
}

@FormFactorPreviews
@Composable
internal fun ChartStandardRankedPreview() {
    ChartPreview(Chart.TOP_100_ANIME, ListLayout.Standard)
}

@FormFactorPreviews
@Composable
internal fun ChartCompactPreview() {
    ChartPreview(Chart.TRENDING_ANIME, ListLayout.Compact)
}

@FormFactorPreviews
@Composable
internal fun ChartCompactRankedPreview() {
    ChartPreview(Chart.TOP_100_ANIME, ListLayout.Compact)
}

@FormFactorPreviews
@Composable
internal fun ChartLoadingPreview() {
    ChartPreview(Chart.TRENDING_ANIME, ListLayout.Standard, titles = 0, refresh = LoadState.Loading)
}

@FormFactorPreviews
@Composable
internal fun ChartOfflinePreview() {
    ChartPreview(
        Chart.TRENDING_ANIME,
        ListLayout.Standard,
        titles = 0,
        refresh = LoadState.Error(AppError.Network()),
    )
}

/** The list is short enough that its end is in every window. */
@FormFactorPreviews
@Composable
internal fun ChartLoadMoreFailedPreview() {
    ChartPreview(
        Chart.TRENDING_ANIME,
        ListLayout.Compact,
        titles = 4,
        append = LoadState.Error(AppError.Network()),
    )
}

@Composable
private fun ChartPreview(
    chart: Chart,
    layout: ListLayout,
    titles: Int = PreviewMedia.size,
    refresh: LoadState = Idle,
    append: LoadState = Idle,
) {
    val items = PreviewMedia.take(titles).mapIndexed { index, media -> RankedTitle(rank = index + 1, media) }
    val loadStates = LoadStates(refresh, prepend = Idle, append)
    AniKansoPreview {
        ChartScreen(
            titles = flowOf(PagingData.from(items, loadStates)).collectAsLazyPagingItems(),
            state = ChartState(chart, ChartLook(layout, TitleLanguage.ROMAJI)),
            onEvent = {},
        )
    }
}

private val Idle = LoadState.NotLoading(endOfPaginationReached = false)
