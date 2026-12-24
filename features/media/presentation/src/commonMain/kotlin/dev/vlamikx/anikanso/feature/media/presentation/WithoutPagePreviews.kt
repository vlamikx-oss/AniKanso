// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.media.presentation

import androidx.compose.runtime.Composable
import dev.vlamikx.anikanso.core.designsystem.preview.FormFactorPreviews
import dev.vlamikx.anikanso.core.ui.LoadFailure

@FormFactorPreviews
@Composable
internal fun MediaLoadingPreview() {
    MediaPreview(MediaState.Loading)
}

@FormFactorPreviews
@Composable
internal fun MediaFailedPreview() {
    MediaPreview(MediaState.Failed(LoadFailure.NotAnswering))
}

@FormFactorPreviews
@Composable
internal fun MediaNotFoundPreview() {
    MediaPreview(MediaState.NotFound)
}

@FormFactorPreviews
@Composable
internal fun MediaHiddenFromGuestPreview() {
    MediaPreview(MediaState.Hidden(isGuest = true))
}

@FormFactorPreviews
@Composable
internal fun MediaHiddenFromViewerPreview() {
    MediaPreview(MediaState.Hidden(isGuest = false))
}
