// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.profile.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import dev.vlamikx.anikanso.core.designsystem.adaptive.NavigationLayout
import dev.vlamikx.anikanso.core.designsystem.adaptive.currentNavigationLayout
import dev.vlamikx.anikanso.core.designsystem.component.BarSegment
import dev.vlamikx.anikanso.core.designsystem.component.StackedBar
import dev.vlamikx.anikanso.core.designsystem.component.VerticalBar
import dev.vlamikx.anikanso.core.designsystem.component.VerticalBars
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.model.Country
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.ScoreFormat
import dev.vlamikx.anikanso.core.resources.generated.resources.countdown_days
import dev.vlamikx.anikanso.core.resources.generated.resources.countdown_hours
import dev.vlamikx.anikanso.core.resources.generated.resources.countdown_minutes
import dev.vlamikx.anikanso.core.ui.media.joinedByDots
import dev.vlamikx.anikanso.core.ui.media.label
import dev.vlamikx.anikanso.core.ui.media.scoreText
import dev.vlamikx.anikanso.core.ui.media.smileyOf
import dev.vlamikx.anikanso.core.ui.shareInWords
import dev.vlamikx.anikanso.feature.profile.domain.StatsGroup
import dev.vlamikx.anikanso.feature.profile.domain.lastOfLength
import dev.vlamikx.anikanso.feature.profile.domain.listTimeOf
import dev.vlamikx.anikanso.feature.profile.domain.scoreOfBucket
import dev.vlamikx.anikanso.feature.profile.domain.shownMean
import dev.vlamikx.anikanso.feature.profile.presentation.generated.resources.Res
import dev.vlamikx.anikanso.feature.profile.presentation.generated.resources.stats_chapter_count
import dev.vlamikx.anikanso.feature.profile.presentation.generated.resources.stats_country
import dev.vlamikx.anikanso.feature.profile.presentation.generated.resources.stats_format
import dev.vlamikx.anikanso.feature.profile.presentation.generated.resources.stats_group
import dev.vlamikx.anikanso.feature.profile.presentation.generated.resources.stats_length
import dev.vlamikx.anikanso.feature.profile.presentation.generated.resources.stats_length_chapters
import dev.vlamikx.anikanso.feature.profile.presentation.generated.resources.stats_length_episodes
import dev.vlamikx.anikanso.feature.profile.presentation.generated.resources.stats_read_year
import dev.vlamikx.anikanso.feature.profile.presentation.generated.resources.stats_release_year
import dev.vlamikx.anikanso.feature.profile.presentation.generated.resources.stats_score
import dev.vlamikx.anikanso.feature.profile.presentation.generated.resources.stats_star_count
import dev.vlamikx.anikanso.feature.profile.presentation.generated.resources.stats_status
import dev.vlamikx.anikanso.feature.profile.presentation.generated.resources.stats_title_count
import dev.vlamikx.anikanso.feature.profile.presentation.generated.resources.stats_watch_year
import kotlinx.collections.immutable.toImmutableList
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import dev.vlamikx.anikanso.core.resources.generated.resources.Res as SharedRes

/** A card for each chart of the [type] that has something to show, in two columns in a window of 600 dp or more. */
@Composable
internal fun ChartCards(type: MediaType, overview: OverviewContent.Loaded) {
    val stats = overview.stats
    val words = GroupWords(type, overview.scoreFormat)
    val startYear = if (type == MediaType.ANIME) Res.string.stats_watch_year else Res.string.stats_read_year
    val charts = listOfNotNull(
        chartOf(Res.string.stats_score, stats.scores) { name, groups ->
            VerticalBars(name, groups.map { scoreBar(it, overview.bucketFormat, words) }.toImmutableList())
        },
        chartOf(Res.string.stats_length, stats.lengths) { name, groups ->
            VerticalBars(name, groups.map { lengthBar(it, type, words) }.toImmutableList())
        },
        chartOf(Res.string.stats_status, stats.statuses) { name, groups ->
            GroupsBar(name, groups, words) { stringResource(it.label(type)) }
        },
        chartOf(Res.string.stats_format, stats.formats) { name, groups ->
            GroupsBar(name, groups, words) { stringResource(it.label) }
        },
        chartOf(Res.string.stats_release_year, stats.releaseYears) { name, groups -> YearBars(name, groups, words) },
        chartOf(startYear, stats.startYears) { name, groups -> YearBars(name, groups, words) },
        chartOf(Res.string.stats_country, stats.countries) { name, groups ->
            GroupsBar(name, groups, words) { countryName(it) }
        },
    )
    InColumns(charts) { chart ->
        val name = stringResource(chart.name)
        CardSurface {
            // A screen reader hears it from the chart.
            Text(name, Modifier.clearAndSetSemantics {}, style = MaterialTheme.typography.titleMedium)
            chart.content(name)
        }
    }
}

@Immutable
private class Chart(val name: StringResource, val content: @Composable (name: String) -> Unit)

/** The chart of the [groups], or null when they have no titles. */
private fun <Key> chartOf(
    name: StringResource,
    groups: List<StatsGroup<Key>>,
    content: @Composable (name: String, groups: List<StatsGroup<Key>>) -> Unit,
): Chart? = if (groups.any { it.titles > 0 }) Chart(name) { content(it, groups) } else null

/** One below the other, or two beside each other in a window as wide as those that have a rail. */
@Composable
internal fun <T> InColumns(items: List<T>, item: @Composable (T) -> Unit) {
    val columns = if (currentNavigationLayout() == NavigationLayout.Bar) 1 else 2
    items.chunked(columns).forEach { line ->
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(AniKansoTheme.spacing.medium)) {
            line.forEach { Box(Modifier.weight(1f)) { item(it) } }
            if (line.size < columns) Spacer(Modifier.weight(1f))
        }
    }
}

/** Below it is the score in the [format] that it was counted in: a number, or a smiley. */
@Composable
private fun scoreBar(group: StatsGroup<Int>, format: ScoreFormat, words: GroupWords): VerticalBar {
    val score = format.scoreOfBucket(group.key)
    val number = scoreText(score)
    return when (format) {
        ScoreFormat.POINT_3 -> {
            val (icon, word) = smileyOf(score.toInt())
            val label = stringResource(word)
            VerticalBar(label, group.titles, words.of(label, group), icon)
        }

        ScoreFormat.POINT_5 -> {
            val stars = pluralStringResource(Res.plurals.stats_star_count, group.key, group.key)
            VerticalBar(number, group.titles, words.of(stars, group))
        }

        ScoreFormat.POINT_100, ScoreFormat.POINT_10_DECIMAL, ScoreFormat.POINT_10 ->
            VerticalBar(number, group.titles, words.of(number, group))
    }
}

@Composable
private fun lengthBar(group: StatsGroup<String>, type: MediaType, words: GroupWords): VerticalBar {
    val range = group.key.replace('-', '–')
    val parts = if (type == MediaType.ANIME) Res.plurals.stats_length_episodes else Res.plurals.stats_length_chapters
    val inWords = pluralStringResource(parts, lastOfLength(group.key), range)
    return VerticalBar(range, group.titles, words.of(inWords, group))
}

/** The latest years are the ones someone looks for first. */
@Composable
private fun YearBars(name: String, groups: List<StatsGroup<Int>>, words: GroupWords) {
    val bars = groups.map { VerticalBar("${it.key}", it.titles, words.of("${it.key}", it)) }
    VerticalBars(name, bars.toImmutableList(), startsAtEnd = true)
}

/** How the titles split into [groups], each with the name that [label] gives its key. */
@Composable
private fun <Key> GroupsBar(
    name: String,
    groups: List<StatsGroup<Key>>,
    words: GroupWords,
    label: @Composable (Key) -> String,
) {
    val all = groups.sumOf { it.titles }
    val segments = groups.map { group ->
        val groupName = label(group.key)
        val share = shareInWords(group.titles, all)
        BarSegment(
            label = groupName,
            count = group.titles,
            value = listOf(countText(group.titles), share).joinedByDots(),
            tooltip = words.of(groupName, group, share),
        )
    }
    StackedBar(name, segments.toImmutableList())
}

/** The country of AniList's two-letter [code], or the code of one that the app has no name for. */
@Composable
private fun countryName(code: String): String =
    Country.entries.find { it.code == code }?.let { stringResource(it.label) } ?: code

/** Says what a part of a chart of the [type] stands for, with its mean in the Viewer's [scoreFormat]. */
@Immutable
private class GroupWords(private val type: MediaType, private val scoreFormat: ScoreFormat) {

    /** Such as "8.5: 4 titles · 3d 4h · Mean score: 8.5". What nobody watched, read or scored yet is left out. */
    @Composable
    fun of(label: String, group: StatsGroup<*>, share: String? = null): String {
        val figures = listOfNotNull(
            pluralStringResource(Res.plurals.stats_title_count, group.titles, countText(group.titles)),
            share,
            group.amount.takeIf { it > 0 }?.let { amountText(it) },
            scoreFormat.shownMean(group.meanScore)?.let { meanInWords(it, scoreFormat) },
        )
        return stringResource(Res.string.stats_group, label, figures.joinedByDots())
    }

    @Composable
    private fun amountText(amount: Int): String = when (type) {
        MediaType.ANIME -> timeText(amount)
        MediaType.MANGA -> pluralStringResource(Res.plurals.stats_chapter_count, amount, countText(amount))
    }
}

/** Such as "3d 4h". */
@Composable
private fun timeText(minutes: Int): String {
    val time = listTimeOf(minutes)
    return when {
        time.days > 0 -> stringResource(SharedRes.string.countdown_days, time.days, time.hours)
        time.hours > 0 -> stringResource(SharedRes.string.countdown_hours, time.hours, time.minutes)
        else -> stringResource(SharedRes.string.countdown_minutes, time.minutes)
    }
}
