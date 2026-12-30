// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.profile.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.vlamikx.anikanso.core.designsystem.component.ClickableSurface
import dev.vlamikx.anikanso.core.designsystem.component.Hint
import dev.vlamikx.anikanso.core.designsystem.component.IconValue
import dev.vlamikx.anikanso.core.designsystem.component.Placeholder
import dev.vlamikx.anikanso.core.designsystem.component.WrappingRow
import dev.vlamikx.anikanso.core.designsystem.icon.AppIcons
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.ScoreFormat
import dev.vlamikx.anikanso.core.ui.LoadingMessage
import dev.vlamikx.anikanso.core.ui.LocalAniListCountdown
import dev.vlamikx.anikanso.core.ui.media.smileyOf
import dev.vlamikx.anikanso.feature.profile.domain.daysOf
import dev.vlamikx.anikanso.feature.profile.domain.shownMean
import dev.vlamikx.anikanso.feature.profile.presentation.generated.resources.Res
import dev.vlamikx.anikanso.feature.profile.presentation.generated.resources.stats_anime
import dev.vlamikx.anikanso.feature.profile.presentation.generated.resources.stats_chapters_read
import dev.vlamikx.anikanso.feature.profile.presentation.generated.resources.stats_days_watched
import dev.vlamikx.anikanso.feature.profile.presentation.generated.resources.stats_manga
import dev.vlamikx.anikanso.feature.profile.presentation.generated.resources.stats_no_anime
import dev.vlamikx.anikanso.feature.profile.presentation.generated.resources.stats_no_manga
import dev.vlamikx.anikanso.feature.profile.presentation.generated.resources.stats_titles
import org.jetbrains.compose.resources.stringResource

/** The anime of the Library: the titles, the days watched and the mean score. A click opens their Stats. */
@Composable
internal fun AnimeCard(totals: Totals, scoreFormat: ScoreFormat, onClick: () -> Unit) {
    TotalsCard(
        type = MediaType.ANIME,
        totals = totals,
        scoreFormat = scoreFormat,
        onClick = onClick,
    ) {
        val days = decimalText(daysOf(totals.amount))
        CardValue(AppIcons.TimeWatched, days, stringResource(Res.string.stats_days_watched, days))
    }
}

/** The manga of the Library: the titles, the chapters read and the mean score. A click opens their Stats. */
@Composable
internal fun MangaCard(totals: Totals, scoreFormat: ScoreFormat, onClick: () -> Unit) {
    TotalsCard(
        type = MediaType.MANGA,
        totals = totals,
        scoreFormat = scoreFormat,
        onClick = onClick,
    ) {
        val chapters = countText(totals.amount)
        CardValue(AppIcons.Chapters, chapters, stringResource(Res.string.stats_chapters_read, chapters))
    }
}

/**
 * The card of one [type]. When the Library has nothing of it, the card says so and opens nothing. [amount] is the value
 * in the middle.
 */
@Composable
private fun TotalsCard(
    type: MediaType,
    totals: Totals,
    scoreFormat: ScoreFormat,
    onClick: () -> Unit,
    amount: @Composable () -> Unit,
) {
    val anime = type == MediaType.ANIME
    CardSurface(onClick = onClick.takeIf { totals.titles > 0 }) {
        Text(
            text = stringResource(if (anime) Res.string.stats_anime else Res.string.stats_manga),
            modifier = Modifier.semantics { heading() },
            style = MaterialTheme.typography.titleMedium,
        )
        if (totals.titles == 0) {
            Text(
                text = stringResource(if (anime) Res.string.stats_no_anime else Res.string.stats_no_manga),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
        } else {
            WrappingRow {
                val titles = countText(totals.titles)
                CardValue(AppIcons.Titles, titles, stringResource(Res.string.stats_titles, titles))
                amount()
                scoreFormat.shownMean(totals.meanScore)?.let { MeanScore(it, scoreFormat) }
            }
        }
    }
}

/** The mean of the Viewer's scores as they [show][shown] in their [format]: a number, or the smiley. */
@Composable
private fun MeanScore(shown: Double, format: ScoreFormat) {
    if (format == ScoreFormat.POINT_3) {
        SmileyMean(shown.toInt())
    } else {
        CardValue(AppIcons.MeanScore, meanNumber(shown, format), meanInWords(shown, format))
    }
}

@Composable
private fun SmileyMean(smiley: Int) {
    Hint(meanInWords(smiley.toDouble(), ScoreFormat.POINT_3)) {
        val size = Modifier.size(with(LocalDensity.current) { MaterialTheme.typography.titleLarge.lineHeight.toDp() })
        Row(horizontalArrangement = Arrangement.spacedBy(AniKansoTheme.spacing.extraSmall)) {
            Icon(
                painter = AppIcons.MeanScore.painter(filled = true),
                contentDescription = null,
                modifier = size,
                tint = MaterialTheme.colorScheme.primary,
            )
            Icon(smileyOf(smiley).first.painter(), contentDescription = null, modifier = size)
        }
    }
}

@Composable
private fun CardValue(icon: AppIcons, value: String, hint: String) {
    IconValue(icon, value, hint, filled = true, textStyle = MaterialTheme.typography.titleLarge)
}

/** A card as wide as there is room for. With an [onClick] all of it is one button. */
@Composable
internal fun CardSurface(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        if (onClick == null) {
            CardContent(content = content)
        } else {
            ClickableSurface(onClick, Modifier.pointerHoverIcon(PointerIcon.Hand)) {
                CardContent(Modifier.fillMaxWidth(), content)
            }
        }
    }
}

@Composable
private fun CardContent(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Column(
        modifier = modifier.padding(AniKansoTheme.spacing.medium),
        verticalArrangement = Arrangement.spacedBy(AniKansoTheme.spacing.medium),
    ) { content() }
}

/** Placeholders for both cards, or the time left while AniList asks the app to wait. */
@Composable
internal fun LoadingStatsCards() {
    val wait by LocalAniListCountdown.current.collectAsState(initial = null)
    if (wait != null) {
        LoadingMessage()
    } else {
        Column(
            // A screen reader hears that something is loading, once.
            modifier = Modifier.clearAndSetSemantics { progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate },
            verticalArrangement = Arrangement.spacedBy(AniKansoTheme.spacing.medium),
        ) {
            repeat(2) {
                CardSurface {
                    Placeholder(
                        Modifier.padding(
                            vertical = AniKansoTheme.spacing.extraSmall,
                        ).size(width = 64.dp, height = 16.dp),
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(AniKansoTheme.spacing.medium),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        repeat(VALUES) {
                            Placeholder(Modifier.size(width = 56.dp, height = 28.dp), MaterialTheme.shapes.extraSmall)
                        }
                    }
                }
            }
        }
    }
}

/** How many values a card has. */
private const val VALUES = 3
