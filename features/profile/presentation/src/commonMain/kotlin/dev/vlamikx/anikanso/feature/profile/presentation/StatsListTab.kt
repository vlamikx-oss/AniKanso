// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.profile.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.plus
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.vlamikx.anikanso.core.designsystem.component.AdaptiveGrid
import dev.vlamikx.anikanso.core.designsystem.component.ChoiceChips
import dev.vlamikx.anikanso.core.designsystem.component.CoverImage
import dev.vlamikx.anikanso.core.designsystem.component.Placeholder
import dev.vlamikx.anikanso.core.designsystem.component.StatePage
import dev.vlamikx.anikanso.core.designsystem.component.StoredImage
import dev.vlamikx.anikanso.core.designsystem.icon.AppIcons
import dev.vlamikx.anikanso.core.designsystem.motion.movingItem
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.ScoreFormat
import dev.vlamikx.anikanso.core.ui.media.joinedByDots
import dev.vlamikx.anikanso.core.ui.paging.LoadingGrid
import dev.vlamikx.anikanso.core.ui.withoutMargins
import dev.vlamikx.anikanso.feature.profile.domain.StatsGenre
import dev.vlamikx.anikanso.feature.profile.domain.StatsGroup
import dev.vlamikx.anikanso.feature.profile.domain.StatsItem
import dev.vlamikx.anikanso.feature.profile.domain.StatsList
import dev.vlamikx.anikanso.feature.profile.domain.StatsPerson
import dev.vlamikx.anikanso.feature.profile.domain.StatsSort
import dev.vlamikx.anikanso.feature.profile.domain.StatsStudio
import dev.vlamikx.anikanso.feature.profile.domain.StatsTag
import dev.vlamikx.anikanso.feature.profile.domain.shownMean
import dev.vlamikx.anikanso.feature.profile.domain.top
import dev.vlamikx.anikanso.feature.profile.presentation.generated.resources.Res
import dev.vlamikx.anikanso.feature.profile.presentation.generated.resources.stats_nothing
import dev.vlamikx.anikanso.feature.profile.presentation.generated.resources.stats_nothing_scored
import dev.vlamikx.anikanso.feature.profile.presentation.generated.resources.stats_rank
import dev.vlamikx.anikanso.feature.profile.presentation.generated.resources.stats_sort_chapters
import dev.vlamikx.anikanso.feature.profile.presentation.generated.resources.stats_sort_mean_score
import dev.vlamikx.anikanso.feature.profile.presentation.generated.resources.stats_sort_time
import dev.vlamikx.anikanso.feature.profile.presentation.generated.resources.stats_sort_titles
import dev.vlamikx.anikanso.feature.profile.presentation.generated.resources.stats_top_by_chapters
import dev.vlamikx.anikanso.feature.profile.presentation.generated.resources.stats_top_by_mean_score
import dev.vlamikx.anikanso.feature.profile.presentation.generated.resources.stats_top_by_time
import dev.vlamikx.anikanso.feature.profile.presentation.generated.resources.stats_top_by_titles
import kotlinx.collections.immutable.toImmutableList
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** What an open list tab shows: the [list] of the [type] in [overview], in the order of the [sort]. */
@Immutable
internal data class OpenList(
    val type: MediaType,
    val list: StatsList,
    val sort: StatsSort,
    val overview: OverviewContent.Loaded,
)

/**
 * The first rows of the [open] list: genres, tags, people or studios. Another sort slides them to their new places. The
 * chips scroll with them.
 */
@Composable
internal fun StatsListTab(
    open: OpenList,
    gridState: LazyGridState,
    onEvent: (StatsEvent) -> Unit,
    contentPadding: PaddingValues,
) {
    val type = open.type
    val sort = open.sort
    val rows = remember(open.overview.stats, open.list, sort) { open.overview.stats.top(open.list, sort) }
    // With titles but no scores, only the mean score has no rows. The chips stay then: they lead back to the others.
    val unscored = rows.isEmpty() && open.overview.stats.top(open.list, StatsSort.TITLES).isNotEmpty()
    if (rows.isEmpty() && !unscored) {
        StatePage(AppIcons.Titles, stringResource(Res.string.stats_nothing), contentPadding)
        return
    }
    ListMargins(contentPadding) { margins ->
        AdaptiveGrid(
            modifier = Modifier.fillMaxSize(),
            state = gridState,
            contentPadding = margins,
            lineGap = AniKansoTheme.spacing.small,
        ) {
            item(key = "sort", span = { GridItemSpan(maxLineSpan) }) {
                SortChips(type, sort, onPick = { onEvent(StatsEvent.SortPicked(it)) })
            }
            item(key = "heading", span = { GridItemSpan(maxLineSpan) }) {
                ListHeading(stringResource(if (unscored) Res.string.stats_nothing_scored else sort.heading(type)))
            }
            itemsIndexed(rows, key = { _, group -> group.key.listKey }) { index, group ->
                StatsRow(
                    rank = index + 1,
                    group = group,
                    figures = figuresOf(group, type, open.overview.scoreFormat),
                    onClick = { onEvent(StatsEvent.ItemClicked(group.key)) },
                    modifier = movingItem(MaterialTheme.motionScheme).testTag(TestTags.STATS_ITEM),
                )
            }
        }
    }
}

@Composable
private fun ListHeading(text: String) =
    Text(text, modifier = Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)

/** Placeholders for the rows of the [list], or the time left while AniList asks the app to wait. */
@Composable
internal fun LoadingStatsList(list: StatsList, contentPadding: PaddingValues) {
    ListMargins(contentPadding) { margins ->
        LoadingGrid(margins, AniKansoTheme.sizes.minColumnWidth, lineGap = AniKansoTheme.spacing.small) {
            CardSurface {
                RowLayout(
                    rank = { Placeholder(Modifier.size(width = 24.dp, height = 14.dp)) },
                    portrait = if (list.hasPortraits) {
                        { Placeholder(Modifier.size(PortraitSize), MaterialTheme.shapes.medium) }
                    } else {
                        null
                    },
                ) {
                    Placeholder(Modifier.size(width = 120.dp, height = 14.dp))
                    Placeholder(Modifier.size(width = 176.dp, height = 12.dp))
                }
            }
        }
    }
}

/** Keeps the list as wide as the Overview. The mouse wheel scrolls it from beside it, too. */
@Composable
private fun ListMargins(contentPadding: PaddingValues, content: @Composable (PaddingValues) -> Unit) {
    val margin = AniKansoTheme.spacing.medium
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val beside = ((maxWidth - AniKansoTheme.sizes.maxContentWidth) / 2).coerceAtLeast(0.dp) + margin
        content(contentPadding + PaddingValues(horizontal = beside, vertical = margin))
    }
}

@Composable
private fun SortChips(type: MediaType, sort: StatsSort, onPick: (StatsSort) -> Unit) {
    val margin = AniKansoTheme.spacing.medium
    ChoiceChips(
        options = StatsSort.entries.toImmutableList(),
        selected = sort,
        onSelect = onPick,
        label = { stringResource(it.label(type)) },
        // To the edges of the window, where they don't fit.
        modifier = Modifier.withoutMargins(margin),
        contentPadding = PaddingValues(horizontal = margin),
    )
}

@Composable
private fun StatsRow(
    rank: Int,
    group: StatsGroup<StatsItem>,
    figures: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val item = group.key
    CardSurface(modifier, onClick) {
        RowLayout(
            rank = {
                Text(
                    text = stringResource(Res.string.stats_rank, rank),
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.titleSmall,
                )
            },
            portrait = if (item is StatsPerson) {
                {
                    val portrait = StoredImage.portrait(medium = item.image, large = null)
                    CoverImage(portrait, null, Modifier.size(PortraitSize), MaterialTheme.shapes.medium)
                }
            } else {
                null
            },
        ) {
            Text(item.name, style = MaterialTheme.typography.titleMedium)
            Text(
                text = figures,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

/** The place in the list, a [portrait] if the list has those, and the [texts] below each other. */
@Composable
private fun RowLayout(
    rank: @Composable () -> Unit,
    portrait: (@Composable () -> Unit)?,
    texts: @Composable () -> Unit,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(AniKansoTheme.spacing.medium),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // As wide as the longest one, so that the names are in a line.
        Row(Modifier.widthIn(min = rankWidth)) { rank() }
        portrait?.invoke()
        Column(Modifier.weight(1f), Arrangement.spacedBy(AniKansoTheme.spacing.extraSmall)) { texts() }
    }
}

/** Such as "4 titles · Mean score: 8.5 · 3d 4h". What nobody scored, watched or read yet is left out. */
@Composable
private fun figuresOf(group: StatsGroup<*>, type: MediaType, scoreFormat: ScoreFormat): String = listOfNotNull(
    titlesText(group.titles),
    scoreFormat.shownMean(group.meanScore)?.let { meanInWords(it, scoreFormat) },
    group.amount.takeIf { it > 0 }?.let { amountText(it, type) },
).joinedByDots()

/** What tells an item from the others of its list. */
private val StatsItem.listKey: Any
    get() = when (this) {
        is StatsGenre -> name
        is StatsTag -> id
        is StatsPerson -> id
        is StatsStudio -> id
    }

private val StatsList.hasPortraits: Boolean get() = this == StatsList.STAFF || this == StatsList.VOICE_ACTORS

private fun StatsSort.label(type: MediaType): StringResource = when (this) {
    StatsSort.TITLES -> Res.string.stats_sort_titles
    StatsSort.MEAN_SCORE -> Res.string.stats_sort_mean_score
    StatsSort.AMOUNT -> if (type == MediaType.ANIME) Res.string.stats_sort_time else Res.string.stats_sort_chapters
}

private fun StatsSort.heading(type: MediaType): StringResource = when (this) {
    StatsSort.TITLES -> Res.string.stats_top_by_titles
    StatsSort.MEAN_SCORE -> Res.string.stats_top_by_mean_score
    StatsSort.AMOUNT -> if (type == MediaType.ANIME) Res.string.stats_top_by_time else Res.string.stats_top_by_chapters
}

/** It grows with the text. */
private val rankWidth: Dp
    @Composable
    @ReadOnlyComposable
    get() = with(LocalDensity.current) { 28.sp.toDp() }

private val PortraitSize = DpSize(width = 48.dp, height = 64.dp)
