// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.profile.presentation

import androidx.compose.runtime.Composable
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.ScoreFormat
import dev.vlamikx.anikanso.core.resources.generated.resources.countdown_days
import dev.vlamikx.anikanso.core.resources.generated.resources.countdown_hours
import dev.vlamikx.anikanso.core.resources.generated.resources.countdown_minutes
import dev.vlamikx.anikanso.core.resources.generated.resources.score_decimal
import dev.vlamikx.anikanso.core.ui.media.smileyOf
import dev.vlamikx.anikanso.feature.profile.domain.Decimal
import dev.vlamikx.anikanso.feature.profile.domain.groupedCount
import dev.vlamikx.anikanso.feature.profile.domain.listTimeOf
import dev.vlamikx.anikanso.feature.profile.domain.toDecimal
import dev.vlamikx.anikanso.feature.profile.presentation.generated.resources.Res
import dev.vlamikx.anikanso.feature.profile.presentation.generated.resources.number_group_separator
import dev.vlamikx.anikanso.feature.profile.presentation.generated.resources.stats_chapter_count
import dev.vlamikx.anikanso.feature.profile.presentation.generated.resources.stats_mean_score
import dev.vlamikx.anikanso.feature.profile.presentation.generated.resources.stats_mean_score_stars
import dev.vlamikx.anikanso.feature.profile.presentation.generated.resources.stats_title_count
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import dev.vlamikx.anikanso.core.resources.generated.resources.Res as SharedRes

/** A mean that [shows][shown] as a number in its [format], such as "8.0". */
@Composable
internal fun meanNumber(shown: Double, format: ScoreFormat): String =
    if (format == ScoreFormat.POINT_10_DECIMAL) decimalText(shown.toDecimal()) else shown.toInt().toString()

/** Such as "Mean score: 8.0", "Mean score: 4 of 5 stars" or "Mean score: Liked". */
@Composable
internal fun meanInWords(shown: Double, format: ScoreFormat): String = when (format) {
    ScoreFormat.POINT_3 ->
        stringResource(Res.string.stats_mean_score, stringResource(smileyOf(shown.toInt()).second))

    ScoreFormat.POINT_5 -> stringResource(Res.string.stats_mean_score_stars, shown.toInt())

    ScoreFormat.POINT_100, ScoreFormat.POINT_10_DECIMAL, ScoreFormat.POINT_10 ->
        stringResource(Res.string.stats_mean_score, meanNumber(shown, format))
}

@Composable
internal fun decimalText(number: Decimal): String =
    stringResource(SharedRes.string.score_decimal, number.whole, number.tenth)

@Composable
internal fun countText(count: Int): String = groupedCount(count, stringResource(Res.string.number_group_separator))

/** The time watched or the chapters read of titles of the [type], such as "3d 4h" or "120 chapters". */
@Composable
internal fun amountText(amount: Int, type: MediaType): String = when (type) {
    MediaType.ANIME -> timeText(amount)
    MediaType.MANGA -> pluralStringResource(Res.plurals.stats_chapter_count, amount, countText(amount))
}

/** Such as "4 titles". */
@Composable
internal fun titlesText(titles: Int): String =
    pluralStringResource(Res.plurals.stats_title_count, titles, countText(titles))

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
