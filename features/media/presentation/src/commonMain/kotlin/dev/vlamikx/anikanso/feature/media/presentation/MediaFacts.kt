// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.media.presentation

import androidx.compose.runtime.Composable
import dev.vlamikx.anikanso.core.model.MediaCard
import dev.vlamikx.anikanso.core.model.MediaStatus
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.resources.generated.resources.chapter_count
import dev.vlamikx.anikanso.core.resources.generated.resources.episode_count
import dev.vlamikx.anikanso.core.resources.generated.resources.score_decimal
import dev.vlamikx.anikanso.core.ui.media.label
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.Res
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.count_millions
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.count_thousands
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.duration_hours
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.duration_hours_minutes
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.duration_minutes
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.status_airing
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.status_cancelled
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.status_finished
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.status_not_yet_aired
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.status_not_yet_published
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.status_on_hiatus
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.status_publishing
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import dev.vlamikx.anikanso.core.resources.generated.resources.Res as SharedRes

/**
 * What this is, such as "TV · 12 episodes · Airing", without what AniList doesn't know. For a single episode, such as a
 * movie, its [duration] in minutes says more than their number.
 */
@Composable
internal fun MediaCard.facts(duration: Int?): String = listOfNotNull(
    format?.let { stringResource(it.label) },
    length(duration),
    status?.let { stringResource(it.words(type)) },
).joinToString(" · ")

@Composable
private fun MediaCard.length(duration: Int?): String? {
    val episodes = episodes
    val chapters = chapters
    return when (type) {
        MediaType.ANIME -> when {
            episodes == null -> null
            episodes == 1 && duration != null -> durationText(duration)
            else -> pluralStringResource(SharedRes.plurals.episode_count, episodes, episodes)
        }

        MediaType.MANGA -> chapters?.let { pluralStringResource(SharedRes.plurals.chapter_count, it, it) }
    }
}

/** Such as "1h 47m", "2h" or "24 min". */
@Composable
private fun durationText(minutes: Int): String {
    val hours = minutes / MINUTES_PER_HOUR
    val rest = minutes % MINUTES_PER_HOUR
    return when {
        hours == 0 -> stringResource(Res.string.duration_minutes, rest)
        rest == 0 -> stringResource(Res.string.duration_hours, hours)
        else -> stringResource(Res.string.duration_hours_minutes, hours, rest)
    }
}

/** An anime airs where a manga is published. */
private fun MediaStatus.words(type: MediaType): StringResource = when (this) {
    MediaStatus.RELEASING ->
        if (type == MediaType.ANIME) Res.string.status_airing else Res.string.status_publishing

    MediaStatus.NOT_YET_RELEASED ->
        if (type == MediaType.ANIME) Res.string.status_not_yet_aired else Res.string.status_not_yet_published

    MediaStatus.FINISHED -> Res.string.status_finished

    MediaStatus.CANCELLED -> Res.string.status_cancelled

    MediaStatus.HIATUS -> Res.string.status_on_hiatus
}

/** [count] in two or three digits, rounded down: "950", "3.6k", "125k" or "1.2M". */
@Composable
internal fun compactCount(count: Int): String = when {
    count < THOUSAND -> count.toString()
    count < MILLION -> stringResource(Res.string.count_thousands, shortened(count, THOUSAND))
    else -> stringResource(Res.string.count_millions, shortened(count, MILLION))
}

/** How many times [unit] is in [count], with one decimal below ten unless that is a zero. */
@Composable
private fun shortened(count: Int, unit: Int): String {
    val whole = count / unit
    val tenths = count % unit / (unit / TENTHS)
    return if (whole >= TENTHS || tenths == 0) {
        whole.toString()
    } else {
        stringResource(SharedRes.string.score_decimal, whole, tenths)
    }
}

private const val MINUTES_PER_HOUR = 60
private const val THOUSAND = 1_000
private const val MILLION = 1_000_000
private const val TENTHS = 10
