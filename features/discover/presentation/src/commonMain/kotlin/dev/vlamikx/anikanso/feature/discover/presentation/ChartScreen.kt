// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.discover.presentation

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.plus
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.paging.LoadState
import androidx.paging.LoadStates
import androidx.paging.PagingData
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import androidx.paging.compose.itemKey
import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.designsystem.component.AdaptiveGrid
import dev.vlamikx.anikanso.core.designsystem.component.RefreshBox
import dev.vlamikx.anikanso.core.designsystem.component.ScreenScaffold
import dev.vlamikx.anikanso.core.designsystem.motion.Swapping
import dev.vlamikx.anikanso.core.designsystem.preview.AniKansoPreview
import dev.vlamikx.anikanso.core.designsystem.preview.FormFactorPreviews
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.model.Chart
import dev.vlamikx.anikanso.core.model.ListLayout
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.core.ui.AppShortcuts
import dev.vlamikx.anikanso.core.ui.BackButton
import dev.vlamikx.anikanso.core.ui.KeyboardShortcutAction
import dev.vlamikx.anikanso.core.ui.LoadFailure
import dev.vlamikx.anikanso.core.ui.media.CatalogueCard
import dev.vlamikx.anikanso.core.ui.media.CatalogueCardPlaceholder
import dev.vlamikx.anikanso.core.ui.paging.FailedList
import dev.vlamikx.anikanso.core.ui.paging.ListEnd
import dev.vlamikx.anikanso.core.ui.paging.LoadingGrid
import dev.vlamikx.anikanso.core.ui.paging.PagedContent
import dev.vlamikx.anikanso.core.ui.paging.listEnd
import dev.vlamikx.anikanso.core.ui.paging.toContent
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
// `TopAppBar` is experimental in Material 3. Every opt-in is allowed where an API needs it (ADR-0014).
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ChartScreen(
    titles: LazyPagingItems<RankedTitle>,
    state: ChartState,
    onEvent: (ChartEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    ScreenScaffold(
        modifier = modifier.testTag(TestTags.CHART_SCREEN),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(state.chart.title)) },
                navigationIcon = { BackButton(onClick = { onEvent(ChartEvent.BackClicked) }) },
            )
        },
    ) { contentPadding ->
        ChartContent(
            titles = titles,
            grid = ChartGrid(
                look = state.look,
                refreshing = state.refreshing,
                margin = PaddingValues(AniKansoTheme.spacing.medium),
                ranked = state.chart.length != null,
                library = state.library,
            ),
            actions = ChartActions(
                onRefresh = { onEvent(ChartEvent.Refresh) },
                onOpenMedia = { onEvent(ChartEvent.MediaClicked(it)) },
                onMenu = onEvent,
            ),
            contentPadding = contentPadding,
            // No Chart is ever empty, so AniList's answer was broken.
            whenEmpty = { FailedList(LoadFailure.Other, titles::refresh, contentPadding) },
        )
    }
}

/**
 * How a grid of titles shows. The [margin] is around them, inside the window's insets. [ranked] ones are numbered.
 * [library] is null for a Guest.
 */
@Immutable
internal class ChartGrid(
    val look: ChartLook?,
    val refreshing: Boolean,
    val margin: PaddingValues,
    val ranked: Boolean = false,
    val library: ViewerLibrary? = null,
)

/** What a grid of titles can do: fetch them again, open the title with an id, and what is picked in the menu of one. */
@Immutable
internal class ChartActions(
    val onRefresh: () -> Unit,
    val onOpenMedia: (Int) -> Unit,
    val onMenu: (MediaMenuEvent) -> Unit,
)

/**
 * The titles of a Chart, or why there are none, for which [whenEmpty] is there when AniList has none. Pulling down or
 * Ctrl+R refreshes them while there are titles, and loads them where there are none.
 */
@Composable
internal fun ChartContent(
    titles: LazyPagingItems<RankedTitle>,
    grid: ChartGrid,
    actions: ChartActions,
    contentPadding: PaddingValues,
    whenEmpty: @Composable () -> Unit,
) {
    // With no titles the screen itself says that it loads, or why it can't, so there is no refresh to follow.
    val refresh = { if (titles.itemCount > 0) actions.onRefresh() else titles.refresh() }
    KeyboardShortcutAction(AppShortcuts.Refresh, refresh)
    RefreshBox(grid.refreshing, onRefresh = refresh, modifier = Modifier.fillMaxSize()) {
        // Drawn in the wrong layout first, the list would jump.
        val look = grid.look ?: return@RefreshBox
        val gridPadding = contentPadding + grid.margin
        Swapping(titles.loadState.toContent(titles.itemCount)) { content ->
            when (content) {
                PagedContent.Loading -> LoadingGrid(gridPadding, AniKansoTheme.sizes.minColumnWidth) {
                    CatalogueCardPlaceholder(look.layout, Modifier.fillMaxWidth())
                }

                is PagedContent.Failed -> FailedList(content.failure, titles::refresh, contentPadding)

                PagedContent.Empty -> whenEmpty()

                is PagedContent.Items -> Titles(titles, content.end, gridPadding) { title ->
                    CatalogueCard(
                        media = title.media,
                        titleLanguage = look.titleLanguage,
                        layout = look.layout,
                        modifier = Modifier.testTag(TestTags.CHART_TITLE),
                        rank = title.rank.takeIf { grid.ranked },
                        status = grid.library?.statuses?.get(title.media.id),
                        contextMenu = mediaMenu(title.media, look.titleLanguage, grid.library, actions.onMenu),
                        longPress = editEntry(title.media, grid.library, actions.onMenu),
                        onClick = { actions.onOpenMedia(title.media.id) },
                    )
                }
            }
        }
    }
}

@Composable
private fun Titles(
    titles: LazyPagingItems<RankedTitle>,
    end: ListEnd,
    contentPadding: PaddingValues,
    card: @Composable (RankedTitle) -> Unit,
) {
    AdaptiveGrid(Modifier.fillMaxSize(), contentPadding = contentPadding) {
        // By rank and not by media: a Chart may hold the same media twice.
        items(titles.itemCount, key = titles.itemKey { it.rank }) { index ->
            titles[index]?.let { card(it) }
        }
        listEnd(end, onRetry = titles::retry)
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
internal fun ChartPreview(
    chart: Chart,
    layout: ListLayout,
    titles: Int = PreviewMedia.size,
    refresh: LoadState = Idle,
    append: LoadState = Idle,
    library: ViewerLibrary? = null,
) {
    val items = PreviewMedia.take(titles).mapIndexed { index, media -> RankedTitle(rank = index + 1, media) }
    val loadStates = LoadStates(refresh, prepend = Idle, append)
    AniKansoPreview {
        ChartScreen(
            titles = flowOf(PagingData.from(items, loadStates)).collectAsLazyPagingItems(),
            state = ChartState(chart, ChartLook(layout, TitleLanguage.ROMAJI), library = library),
            onEvent = {},
        )
    }
}

private val Idle = LoadState.NotLoading(endOfPaginationReached = false)
