// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.profile.presentation

import androidx.compose.runtime.Composable
import dev.vlamikx.anikanso.core.designsystem.preview.FormFactorPreviews
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.feature.profile.domain.StatsList
import dev.vlamikx.anikanso.feature.profile.domain.StatsSort

// The tabs beside the Overview without rows: an empty list, one without scores and one that is loading.

@FormFactorPreviews
@Composable
internal fun StatsEmptyListPreview() =
    StatsPreview(StatsState.Viewer(MediaType.ANIME, overview = PreviewAnimeOverview, list = StatsList.STUDIOS))

@FormFactorPreviews
@Composable
internal fun StatsUnscoredListPreview() {
    val stats = PreviewAnimeOverview.stats.withLists()
    val unscored = stats.copy(studios = stats.studios.map { it.copy(meanScore = 0.0) })
    val overview = PreviewAnimeOverview.copy(stats = unscored)
    val list = StatsList.STUDIOS
    StatsPreview(StatsState.Viewer(MediaType.ANIME, overview = overview, list = list, sort = StatsSort.MEAN_SCORE))
}

@FormFactorPreviews
@Composable
internal fun StatsLoadingListPreview() = StatsPreview(StatsState.Viewer(MediaType.ANIME, list = StatsList.STAFF))
