// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.profile.presentation

import androidx.compose.runtime.Composable
import dev.vlamikx.anikanso.core.designsystem.preview.FormFactorPreviews
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.feature.profile.domain.StatsList
import dev.vlamikx.anikanso.feature.profile.domain.StatsSort

// The tabs beside the Overview: those of anime, those of manga, an empty one and one that is loading.

@FormFactorPreviews
@Composable
internal fun StatsAnimeGenresPreview() = ListPreview(MediaType.ANIME, StatsList.GENRES)

@FormFactorPreviews
@Composable
internal fun StatsAnimeTagsPreview() = ListPreview(MediaType.ANIME, StatsList.TAGS, StatsSort.MEAN_SCORE)

@FormFactorPreviews
@Composable
internal fun StatsAnimeStaffPreview() = ListPreview(MediaType.ANIME, StatsList.STAFF)

@FormFactorPreviews
@Composable
internal fun StatsAnimeVoiceActorsPreview() = ListPreview(MediaType.ANIME, StatsList.VOICE_ACTORS, StatsSort.AMOUNT)

@FormFactorPreviews
@Composable
internal fun StatsAnimeStudiosPreview() = ListPreview(MediaType.ANIME, StatsList.STUDIOS)

@FormFactorPreviews
@Composable
internal fun StatsMangaGenresPreview() = ListPreview(MediaType.MANGA, StatsList.GENRES)

@FormFactorPreviews
@Composable
internal fun StatsMangaTagsPreview() = ListPreview(MediaType.MANGA, StatsList.TAGS, StatsSort.AMOUNT)

@FormFactorPreviews
@Composable
internal fun StatsMangaStaffPreview() = ListPreview(MediaType.MANGA, StatsList.STAFF, StatsSort.MEAN_SCORE)

@FormFactorPreviews
@Composable
internal fun StatsEmptyListPreview() =
    StatsPreview(StatsState.Viewer(MediaType.ANIME, overview = PreviewAnimeOverview, list = StatsList.STUDIOS))

@FormFactorPreviews
@Composable
internal fun StatsLoadingListPreview() = StatsPreview(StatsState.Viewer(MediaType.ANIME, list = StatsList.STAFF))

@Composable
private fun ListPreview(type: MediaType, list: StatsList, sort: StatsSort = StatsSort.TITLES) {
    val overview = if (type == MediaType.ANIME) PreviewAnimeOverview else PreviewMangaOverview
    val withLists = overview.copy(stats = overview.stats.withLists())
    StatsPreview(StatsState.Viewer(type, overview = withLists, list = list, sort = sort))
}
