// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.media.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.unit.dp
import dev.vlamikx.anikanso.core.designsystem.component.BarSegment
import dev.vlamikx.anikanso.core.designsystem.component.Placeholder
import dev.vlamikx.anikanso.core.designsystem.component.StackedBar
import dev.vlamikx.anikanso.core.designsystem.component.VerticalBar
import dev.vlamikx.anikanso.core.designsystem.component.VerticalBars
import dev.vlamikx.anikanso.core.designsystem.motion.Appearing
import dev.vlamikx.anikanso.core.designsystem.motion.Swapping
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.ScoreFormat
import dev.vlamikx.anikanso.core.ui.groupedCount
import dev.vlamikx.anikanso.core.ui.media.inWords
import dev.vlamikx.anikanso.core.ui.media.joinedByDots
import dev.vlamikx.anikanso.core.ui.media.label
import dev.vlamikx.anikanso.core.ui.media.scoreText
import dev.vlamikx.anikanso.core.ui.media.smileyOf
import dev.vlamikx.anikanso.core.ui.shareInWords
import dev.vlamikx.anikanso.feature.media.domain.MediaRanking
import dev.vlamikx.anikanso.feature.media.domain.MediaStats
import dev.vlamikx.anikanso.feature.media.domain.RankingKind
import dev.vlamikx.anikanso.feature.media.domain.RankingPeriod
import dev.vlamikx.anikanso.feature.media.domain.ScoreCount
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.Res
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.people_count
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.ranking_popular_all_time
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.ranking_popular_season
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.ranking_popular_year
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.ranking_rated_all_time
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.ranking_rated_season
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.ranking_rated_year
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.star_count
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.stats
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.stats_score
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.stats_status
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.stats_value
import kotlinx.collections.immutable.toImmutableList
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * How AniList ranks the title, and how its users' statuses and scores of it spread, or placeholders while [stats] is
 * null. Without any of it there is no card. [type] says whether people watch the title or read it.
 */
@Composable
internal fun ColumnScope.StatsCard(stats: MediaStats?, type: MediaType, showsPlaceholders: Boolean) {
    Appearing(visible = stats?.isEmpty?.not() ?: showsPlaceholders) {
        SectionCard(title = stringResource(Res.string.stats)) {
            Swapping(StatsContent(stats), contentKey = { if (it.stats == null) "placeholders" else "stats" }) { shown ->
                Column(verticalArrangement = Arrangement.spacedBy(AniKansoTheme.spacing.medium)) {
                    if (shown.stats == null) StatsPlaceholder() else Stats(shown.stats, type)
                }
            }
        }
    }
}

/** The [stats] of the title, or null while they are still to come. */
private data class StatsContent(val stats: MediaStats?)

@Composable
private fun Stats(stats: MediaStats, type: MediaType) {
    if (stats.rankings.isNotEmpty()) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(AniKansoTheme.spacing.small),
            verticalArrangement = Arrangement.spacedBy(AniKansoTheme.spacing.small),
        ) { stats.rankings.forEach { RankingChip(it) } }
    }
    if (stats.statuses.isNotEmpty()) StatusSpread(stats.statuses, type)
    if (stats.scores.isNotEmpty()) ScoreSpread(stats.scores, stats.scoreFormat)
}

/** It opens nothing, so unlike the other chips it isn't a button. */
@Composable
private fun RankingChip(ranking: MediaRanking) {
    val colors = MaterialTheme.colorScheme
    Surface(shape = MaterialTheme.shapes.small, color = colors.secondaryContainer) {
        Text(
            text = ranking.inWords(),
            modifier = Modifier.padding(
                horizontal = AniKansoTheme.spacing.medium,
                vertical = AniKansoTheme.spacing.small,
            ),
            style = MaterialTheme.typography.labelLarge,
        )
    }
}

@Composable
private fun MediaRanking.inWords(): String {
    val isRated = kind == RankingKind.RATED
    return when (val period = period) {
        RankingPeriod.AllTime -> stringResource(
            if (isRated) Res.string.ranking_rated_all_time else Res.string.ranking_popular_all_time,
            rank,
        )

        is RankingPeriod.OfYear -> stringResource(
            if (isRated) Res.string.ranking_rated_year else Res.string.ranking_popular_year,
            rank,
            period.year,
        )

        is RankingPeriod.OfSeason -> stringResource(
            if (isRated) Res.string.ranking_rated_season else Res.string.ranking_popular_season,
            rank,
            period.season.inWords(),
        )
    }
}

@Composable
private fun StatusSpread(statuses: Map<MediaListStatus, Int>, type: MediaType) {
    val everyone = statuses.values.sum()
    Spread(stringResource(Res.string.stats_status)) { name ->
        StackedBar(
            name = name,
            // One that nobody has comes too, so that each status keeps its colour from title to title.
            segments = InBarOrder.map { status ->
                val count = statuses[status] ?: 0
                val label = stringResource(status.label(type))
                val share = shareInWords(count, everyone)
                BarSegment(
                    label = label,
                    count = count,
                    value = listOf(groupedCount(count), share).joinedByDots(),
                    tooltip = listOf(valueInWords(label, count), share).joinedByDots(),
                )
            }.toImmutableList(),
        )
    }
}

@Composable
private fun ScoreSpread(scores: List<ScoreCount>, format: ScoreFormat) {
    Spread(stringResource(Res.string.stats_score)) { name ->
        VerticalBars(name, scores.map { scoreBar(it, format) }.toImmutableList())
    }
}

/** Below it is the score as the Viewer would give it: a number, or a smiley. */
@Composable
private fun scoreBar(scored: ScoreCount, format: ScoreFormat): VerticalBar {
    val number = scoreText(scored.score)
    return when (format) {
        ScoreFormat.POINT_3 -> {
            val (icon, word) = smileyOf(scored.score.toInt())
            val label = stringResource(word)
            VerticalBar(label, scored.count, valueInWords(label, scored.count), icon)
        }

        ScoreFormat.POINT_5 -> {
            val stars = pluralStringResource(Res.plurals.star_count, scored.score.toInt(), scored.score.toInt())
            VerticalBar(number, scored.count, valueInWords(stars, scored.count))
        }

        ScoreFormat.POINT_100, ScoreFormat.POINT_10_DECIMAL, ScoreFormat.POINT_10 ->
            VerticalBar(number, scored.count, valueInWords(number, scored.count))
    }
}

/** Such as "Watching: 1,204 people". */
@Composable
private fun valueInWords(label: String, count: Int): String = stringResource(
    Res.string.stats_value,
    label,
    pluralStringResource(Res.plurals.people_count, count, groupedCount(count)),
)

/** A chart under its [name], which a screen reader hears from the chart. */
@Composable
private fun Spread(name: String, chart: @Composable (name: String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(AniKansoTheme.spacing.small)) {
        Text(
            text = name,
            modifier = Modifier.clearAndSetSemantics {},
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.titleSmall,
        )
        chart(name)
    }
}

/** About as tall as what comes in its place. */
@Composable
private fun StatsPlaceholder() {
    val spacing = AniKansoTheme.spacing
    Column(
        // A screen reader hears that something is loading, once.
        modifier = Modifier.fillMaxWidth().clearAndSetSemantics {
            progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate
        },
        verticalArrangement = Arrangement.spacedBy(spacing.medium),
    ) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(spacing.small),
            verticalArrangement = Arrangement.spacedBy(spacing.small),
        ) { repeat(PLACEHOLDER_CHIPS) { Placeholder(Modifier.size(180.dp, 32.dp), MaterialTheme.shapes.small) } }
        Column(verticalArrangement = Arrangement.spacedBy(spacing.small)) {
            Placeholder(Modifier.size(56.dp, 14.dp))
            Placeholder(Modifier.fillMaxWidth().height(20.dp))
        }
        Column(verticalArrangement = Arrangement.spacedBy(spacing.small)) {
            Placeholder(Modifier.size(56.dp, 14.dp))
            Placeholder(Modifier.fillMaxWidth().height(128.dp), MaterialTheme.shapes.medium)
        }
    }
}

private const val PLACEHOLDER_CHIPS = 4

/** As the Viewer's own statuses are listed: what goes on, what is to come and what is over. */
private val InBarOrder = listOf(
    MediaListStatus.CURRENT,
    MediaListStatus.REPEATING,
    MediaListStatus.PLANNING,
    MediaListStatus.COMPLETED,
    MediaListStatus.PAUSED,
    MediaListStatus.DROPPED,
)
