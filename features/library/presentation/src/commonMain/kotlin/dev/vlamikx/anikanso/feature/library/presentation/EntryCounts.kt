// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.presentation

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.vlamikx.anikanso.core.designsystem.icon.AppIcons
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.model.MediaCard
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.progressTotal
import dev.vlamikx.anikanso.core.resources.generated.resources.chapter_number
import dev.vlamikx.anikanso.core.resources.generated.resources.chapter_of_total
import dev.vlamikx.anikanso.core.resources.generated.resources.episode_number
import dev.vlamikx.anikanso.core.resources.generated.resources.episode_of_total
import dev.vlamikx.anikanso.feature.library.domain.EntryChange
import dev.vlamikx.anikanso.feature.library.domain.MAX_REWATCHES
import dev.vlamikx.anikanso.feature.library.domain.TrackedEntry
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.Res
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.chapters_read
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.episodes_watched
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.one_less
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.one_more
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.reread_times
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.rereads
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.rewatched_times
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.rewatches
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.volume_number
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.volume_of_total
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.volumes_read
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import dev.vlamikx.anikanso.core.resources.generated.resources.Res as SharedRes

/**
 * How much of [media] was watched, beside how often. Of a manga, the chapters read beside the volumes, and how often under
 * them. [onChange] gets each number that differs from the one before.
 */
@Composable
internal fun CountRows(
    media: MediaCard,
    entry: TrackedEntry,
    onChange: (EntryChange) -> Unit,
    modifier: Modifier = Modifier,
) {
    val progress = progressCount(media, entry)
    val rewatches = rewatchCount(media.type, entry)
    Column(modifier.padding(start = RowStartPadding, end = AniKansoTheme.spacing.medium)) {
        if (media.type == MediaType.ANIME) {
            CountPair(progress, rewatches, onChange)
        } else {
            val volumes = volumeCount(media, entry)
            CountPair(progress, volumes, onChange)
            // In the column of the chapters.
            PairedFields(
                firstWidth = progress.width(),
                secondWidth = volumes.width(),
                first = { CountField(rewatches, onChange) },
                second = {},
            )
        }
    }
}

/** What is counted. */
private enum class Counted(val icon: AppIcons, val named: StringResource, val change: (Int) -> EntryChange) {
    Episodes(AppIcons.Episodes, Res.string.episodes_watched, EntryChange::Progress),
    Chapters(AppIcons.Chapters, Res.string.chapters_read, EntryChange::Progress),
    Volumes(AppIcons.Volumes, Res.string.volumes_read, EntryChange::Volumes),
    Rewatches(AppIcons.Rewatching, Res.string.rewatches, EntryChange::Rewatches),
    Rereads(AppIcons.Rewatching, Res.string.rereads, EntryChange::Rewatches),
}

/** One number of the entry. */
private class Count(
    val counted: Counted,
    /** How it stands, such as "Episode 3 of 12". */
    val hint: String,
    val number: Int,
    /** The most it can be, or null when nobody knows. */
    val total: Int?,
    /** The number that is likely the longest. */
    val roomFor: Int,
) {
    /** How many digits its place has room for, and at least two. */
    val digits: Int = maxOf(number, roomFor).toString().length.coerceAtLeast(2)
}

@Composable
private fun progressCount(media: MediaCard, entry: TrackedEntry): Count {
    val isAnime = media.type == MediaType.ANIME
    val total = media.progressTotal
    return Count(
        counted = if (isAnime) Counted.Episodes else Counted.Chapters,
        hint = if (isAnime) {
            numberOf(entry.progress, total, SharedRes.string.episode_number, SharedRes.string.episode_of_total)
        } else {
            numberOf(entry.progress, total, SharedRes.string.chapter_number, SharedRes.string.chapter_of_total)
        },
        number = entry.progress,
        total = total,
        roomFor = total ?: UNKNOWN_TOTAL,
    )
}

@Composable
private fun volumeCount(media: MediaCard, entry: TrackedEntry) = Count(
    counted = Counted.Volumes,
    hint = numberOf(entry.progressVolumes, media.volumes, Res.string.volume_number, Res.string.volume_of_total),
    number = entry.progressVolumes,
    total = media.volumes,
    roomFor = media.volumes ?: UNKNOWN_VOLUMES,
)

@Composable
private fun rewatchCount(type: MediaType, entry: TrackedEntry): Count {
    val isAnime = type == MediaType.ANIME
    val times = if (isAnime) Res.plurals.rewatched_times else Res.plurals.reread_times
    return Count(
        counted = if (isAnime) Counted.Rewatches else Counted.Rereads,
        hint = pluralStringResource(times, entry.rewatches, entry.rewatches),
        number = entry.rewatches,
        total = MAX_REWATCHES,
        // Hardly anybody has more than two digits.
        roomFor = entry.rewatches,
    )
}

@Composable
private fun numberOf(number: Int, total: Int?, alone: StringResource, ofTotal: StringResource): String =
    if (total == null) stringResource(alone, number) else stringResource(ofTotal, number, total)

/** The progress, which is the [first], beside the [second]. */
@Composable
private fun CountPair(first: Count, second: Count, onChange: (EntryChange) -> Unit) = PairedFields(
    firstWidth = first.width(),
    secondWidth = second.width(),
    first = { CountField(first, onChange, Modifier.testTag(TestTags.EDIT_PROGRESS)) },
    second = { CountField(second, onChange) },
)

/** What a [CountField] takes with as many digits as it can have. */
@Composable
private fun Count.width(): Dp {
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.titleLarge
    val density = LocalDensity.current
    val number = remember(digits, measurer, style, density) {
        with(density) { measurer.measure("0".repeat(digits), style, maxLines = 1).size.width.toDp() }
    }
    return CountIconColumn + maxOf(number + AroundNumber, TouchTarget) + TouchTarget * 2
}

/** The [count] as a number to type over, between its icon and − and +. */
@Composable
private fun CountField(count: Count, onChange: (EntryChange) -> Unit, modifier: Modifier = Modifier) {
    val name = stringResource(count.counted.named)
    val picks = rememberNumberPicks(count.number.takeIf { it > 0 })
    val shown = picks.shown ?: 0
    val text = rememberNumberText(picks, shown.toString())
    val most = count.total ?: Int.MAX_VALUE

    // Read when it is needed: what was typed last may not have been drawn yet.
    fun typed() = text.typed.toIntOrNull() ?: shown

    fun pick(number: Int) {
        text.set(number.toString())
        picks.pick(number) { onChange(count.counted.change(it.toInt())) }
    }
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        RowIcon(count.counted.icon, count.hint, Modifier.width(CountIconColumn))
        NumberField(
            text = text,
            name = name,
            input = NumberInput.Count,
            // AniList can have more than the total. That stays until another number is typed.
            onDone = { if (text.isTyping) pick(typed().coerceAtMost(most)) },
            modifier = Modifier.weight(1f),
            boxed = false,
        )
        StepButton(
            icon = AppIcons.Decrease,
            hint = stringResource(Res.string.one_less, name),
            enabled = typed() > 0,
            onClick = { pick((typed() - 1).coerceIn(0, most)) },
        )
        StepButton(
            icon = AppIcons.Increase,
            hint = stringResource(Res.string.one_more, name),
            enabled = typed() < most,
            onClick = { pick((typed() + 1).coerceAtMost(most)) },
        )
    }
}

private val CountIconColumn = 28.dp

/** The space around the number in its box, and what is left for the cursor. */
private val AroundNumber = 10.dp

/** The least width of the number, − and +. */
private val TouchTarget = 48.dp

/** Room for a count that nobody knows the end of. */
private const val UNKNOWN_TOTAL = 999
private const val UNKNOWN_VOLUMES = 99
