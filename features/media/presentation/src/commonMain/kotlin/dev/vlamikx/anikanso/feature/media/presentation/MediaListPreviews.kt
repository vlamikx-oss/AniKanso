// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.media.presentation

import androidx.compose.runtime.Composable
import androidx.paging.LoadState
import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.designsystem.preview.FormFactorPreviews
import dev.vlamikx.anikanso.feature.media.domain.MediaListKind

@FormFactorPreviews
@Composable
internal fun MediaCharactersPreview() {
    MediaListPreview(MediaListKind.CHARACTERS)
}

@FormFactorPreviews
@Composable
internal fun MediaCharactersPureBlackPreview() {
    MediaListPreview(MediaListKind.CHARACTERS, pureBlack = true)
}

@FormFactorPreviews
@Composable
internal fun MediaStaffPreview() {
    MediaListPreview(MediaListKind.STAFF)
}

@FormFactorPreviews
@Composable
internal fun MediaRelationsPreview() {
    MediaListPreview(MediaListKind.RELATIONS)
}

@FormFactorPreviews
@Composable
internal fun MediaRecommendationsPreview() {
    MediaListPreview(MediaListKind.RECOMMENDATIONS)
}

@FormFactorPreviews
@Composable
internal fun MediaCharactersLoadingPreview() {
    MediaListPreview(MediaListKind.CHARACTERS, items = 0, refresh = LoadState.Loading)
}

@FormFactorPreviews
@Composable
internal fun MediaRelationsLoadingPreview() {
    MediaListPreview(MediaListKind.RELATIONS, items = 0, refresh = LoadState.Loading)
}

@FormFactorPreviews
@Composable
internal fun MediaCharactersOfflinePreview() {
    MediaListPreview(MediaListKind.CHARACTERS, items = 0, refresh = LoadState.Error(AppError.Network()))
}

@FormFactorPreviews
@Composable
internal fun MediaRecommendationsEmptyPreview() {
    val atItsEnd = LoadState.NotLoading(endOfPaginationReached = true)
    MediaListPreview(MediaListKind.RECOMMENDATIONS, items = 0, append = atItsEnd)
}

/** The list is short enough that its end is in every window. */
@FormFactorPreviews
@Composable
internal fun MediaStaffLoadMoreFailedPreview() {
    MediaListPreview(MediaListKind.STAFF, items = 3, append = LoadState.Error(AppError.Network()))
}
