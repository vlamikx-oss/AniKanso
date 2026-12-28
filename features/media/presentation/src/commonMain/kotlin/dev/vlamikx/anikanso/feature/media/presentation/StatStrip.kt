// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.media.presentation

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import dev.vlamikx.anikanso.core.designsystem.component.StatTile
import dev.vlamikx.anikanso.core.designsystem.icon.AppIcons
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.model.AiringEpisode
import dev.vlamikx.anikanso.core.resources.generated.resources.average_score
import dev.vlamikx.anikanso.core.resources.generated.resources.episode_airs_in
import dev.vlamikx.anikanso.core.resources.generated.resources.score_percent
import dev.vlamikx.anikanso.core.ui.compactCount
import dev.vlamikx.anikanso.core.ui.media.countdownText
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.Res
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.favourites
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.mean_score
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.next_episode
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.popularity
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Instant
import dev.vlamikx.anikanso.core.resources.generated.resources.Res as SharedRes

/** The title's numbers in one row, which scrolls sideways where it doesn't fit. What AniList doesn't know is left out. */
@Composable
internal fun StatStrip(page: MediaState.Page, modifier: Modifier = Modifier) {
    val media = page.media
    val top = (page.top as? TopContent.Loaded)?.top
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(AniKansoTheme.spacing.medium),
        horizontalArrangement = Arrangement.spacedBy(AniKansoTheme.spacing.small),
    ) {
        // One that has aired since the page was fetched is no longer the next.
        media.nextAiringEpisode?.takeIf { it.airingAt > page.now }?.let { NextEpisodeTile(it, page.now) }
        media.weightedScore?.let { score ->
            val value = stringResource(SharedRes.string.score_percent, score)
            StatTile(AppIcons.AverageScore, value, stringResource(SharedRes.string.average_score, value))
        }
        top?.meanScore?.let { score ->
            val value = stringResource(SharedRes.string.score_percent, score)
            StatTile(AppIcons.MeanScore, value, stringResource(Res.string.mean_score, value))
        }
        top?.popularity?.let { count ->
            val value = compactCount(count)
            StatTile(AppIcons.Popularity, value, stringResource(Res.string.popularity, value))
        }
        top?.favourites?.let { count ->
            val value = compactCount(count)
            StatTile(AppIcons.Favourite, value, stringResource(Res.string.favourites, value))
        }
    }
}

@Composable
private fun NextEpisodeTile(next: AiringEpisode, now: Instant) {
    val left = countdownText(next.airingAt - now)
    StatTile(
        icon = AppIcons.Airing,
        value = stringResource(Res.string.next_episode, next.episode, left),
        hint = stringResource(SharedRes.string.episode_airs_in, next.episode, left),
    )
}
