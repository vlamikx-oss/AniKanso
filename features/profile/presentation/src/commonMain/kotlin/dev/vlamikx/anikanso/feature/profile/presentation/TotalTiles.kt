// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.profile.presentation

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import dev.vlamikx.anikanso.core.designsystem.component.StatTile
import dev.vlamikx.anikanso.core.designsystem.component.WrappingRow
import dev.vlamikx.anikanso.core.designsystem.icon.AppIcons
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.ScoreFormat
import dev.vlamikx.anikanso.core.ui.media.smileyOf
import dev.vlamikx.anikanso.feature.profile.domain.TypeStats
import dev.vlamikx.anikanso.feature.profile.domain.daysOf
import dev.vlamikx.anikanso.feature.profile.domain.shownDeviation
import dev.vlamikx.anikanso.feature.profile.domain.shownMean
import dev.vlamikx.anikanso.feature.profile.presentation.generated.resources.Res
import dev.vlamikx.anikanso.feature.profile.presentation.generated.resources.stats_chapters_read
import dev.vlamikx.anikanso.feature.profile.presentation.generated.resources.stats_days_watched
import dev.vlamikx.anikanso.feature.profile.presentation.generated.resources.stats_deviation
import dev.vlamikx.anikanso.feature.profile.presentation.generated.resources.stats_episodes_watched
import dev.vlamikx.anikanso.feature.profile.presentation.generated.resources.stats_standard_deviation
import dev.vlamikx.anikanso.feature.profile.presentation.generated.resources.stats_titles
import dev.vlamikx.anikanso.feature.profile.presentation.generated.resources.stats_volumes_read
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** The totals of the [type], and how the Viewer's scores spread, which only shows once there are some. */
@Composable
internal fun TotalTiles(type: MediaType, stats: TypeStats, scoreFormat: ScoreFormat) {
    WrappingRow(spacing = AniKansoTheme.spacing.small) {
        TotalTile(AppIcons.Titles, countText(stats.titles), Res.string.stats_titles)
        if (type == MediaType.ANIME) {
            TotalTile(AppIcons.Episodes, countText(stats.episodesWatched), Res.string.stats_episodes_watched)
            TotalTile(AppIcons.TimeWatched, decimalText(daysOf(stats.minutesWatched)), Res.string.stats_days_watched)
        } else {
            TotalTile(AppIcons.Chapters, countText(stats.chaptersRead), Res.string.stats_chapters_read)
            TotalTile(AppIcons.Volumes, countText(stats.volumesRead), Res.string.stats_volumes_read)
        }
        scoreFormat.shownMean(stats.meanScore)?.let { mean ->
            MeanTile(mean, scoreFormat)
            val deviation = decimalText(scoreFormat.shownDeviation(stats.standardDeviation))
            StatTile(icon = null, hint = stringResource(Res.string.stats_standard_deviation, deviation)) {
                Text(stringResource(Res.string.stats_deviation, deviation))
            }
        }
    }
}

@Composable
private fun TotalTile(icon: AppIcons, value: String, hint: StringResource) {
    StatTile(icon, value, stringResource(hint, value))
}

@Composable
private fun MeanTile(shown: Double, format: ScoreFormat) {
    StatTile(AppIcons.MeanScore, meanInWords(shown, format)) {
        if (format == ScoreFormat.POINT_3) {
            val height = with(LocalDensity.current) { LocalTextStyle.current.lineHeight.toDp() }
            Icon(smileyOf(shown.toInt()).first.painter(), contentDescription = null, Modifier.size(height))
        } else {
            Text(meanNumber(shown, format))
        }
    }
}
