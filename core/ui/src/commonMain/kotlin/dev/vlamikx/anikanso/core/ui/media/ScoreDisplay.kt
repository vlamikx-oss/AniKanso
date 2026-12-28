// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.ui.media

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import dev.vlamikx.anikanso.core.designsystem.component.IconValue
import dev.vlamikx.anikanso.core.designsystem.component.WrappingRow
import dev.vlamikx.anikanso.core.designsystem.icon.AppIcons
import dev.vlamikx.anikanso.core.designsystem.preview.AniKansoPreview
import dev.vlamikx.anikanso.core.designsystem.preview.FormFactorPreviews
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.model.ScoreFormat
import dev.vlamikx.anikanso.core.model.shownScore
import dev.vlamikx.anikanso.core.resources.generated.resources.Res
import dev.vlamikx.anikanso.core.resources.generated.resources.score_average
import dev.vlamikx.anikanso.core.resources.generated.resources.score_decimal
import dev.vlamikx.anikanso.core.resources.generated.resources.score_disliked
import dev.vlamikx.anikanso.core.resources.generated.resources.score_liked
import dev.vlamikx.anikanso.core.resources.generated.resources.your_score
import dev.vlamikx.anikanso.core.resources.generated.resources.your_score_stars
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

/**
 * The score the Viewer gave, in their Score [format]: a star and the value, or the smiley alone. Its tooltip says it in
 * words, such as "Your score: 3 of 5 stars". A [raw] score of 0 is unscored, and draws nothing.
 *
 * AniList's average is no score of the Viewer's: it has its own icon, `AppIcons.AverageScore`.
 */
@Composable
fun ScoreDisplay(raw: Int, format: ScoreFormat, modifier: Modifier = Modifier) {
    val shown = format.shownScore(raw) ?: return
    if (format == ScoreFormat.POINT_3) {
        val (icon, name) = smileyOf(shown.toInt())
        val hint = stringResource(Res.string.your_score, stringResource(name))
        HintedIcon(icon, hint, MaterialTheme.colorScheme.primary, modifier)
    } else {
        val value = scoreText(shown)
        val hint = when (format) {
            ScoreFormat.POINT_5 -> stringResource(Res.string.your_score_stars, shown.toInt())
            else -> stringResource(Res.string.your_score, value)
        }
        IconValue(AppIcons.OwnScore, value, hint, modifier, filled = true)
    }
}

/** The icon and the word of [score], one of the three of `ScoreFormat.POINT_3`. */
fun smileyOf(score: Int): Pair<AppIcons, StringResource> = when (score) {
    1 -> AppIcons.Disliked to Res.string.score_disliked
    2 -> AppIcons.Average to Res.string.score_average
    else -> AppIcons.Liked to Res.string.score_liked
}

/** What `shownScore` gave as a number: "8", or "8.5" where there are tenths. */
@Composable
fun scoreText(shown: Double): String {
    val tenths = (shown * TENTHS).roundToInt()
    val whole = tenths / TENTHS
    return if (tenths % TENTHS == 0) {
        whole.toString()
    } else {
        stringResource(Res.string.score_decimal, whole, tenths % TENTHS)
    }
}

private const val TENTHS = 10

/** One line per Score format, each with three scores. */
@FormFactorPreviews
@Composable
internal fun ScoreDisplayPreview() {
    AniKansoPreview {
        Surface(Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier.padding(AniKansoTheme.spacing.medium),
                verticalArrangement = Arrangement.spacedBy(AniKansoTheme.spacing.medium),
            ) {
                ScoreFormat.entries.forEach { format ->
                    WrappingRow { PreviewScores.forEach { raw -> ScoreDisplay(raw, format) } }
                }
            }
        }
    }
}

private val PreviewScores = listOf(30, 57, 85)
