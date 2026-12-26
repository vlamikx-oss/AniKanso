// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.presentation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import dev.vlamikx.anikanso.core.designsystem.component.ModalSheetPreviewFrame
import dev.vlamikx.anikanso.core.designsystem.preview.FormFactorPreviews
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.ScoreFormat
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.core.ui.LoadFailure
import dev.vlamikx.anikanso.core.ui.LocalAniListCountdown
import kotlinx.coroutines.flow.flowOf
import kotlin.time.Duration.Companion.seconds

internal val PreviewEntry = EditEntryState.Title(
    media = PreviewItems.last().media,
    titleLanguage = TitleLanguage.ROMAJI,
    status = MediaListStatus.CURRENT,
    score = ScoreState(ScoreFormat.POINT_10_DECIMAL, shown = 8.5),
)

@FormFactorPreviews
@Composable
internal fun EditEntryScreenPreview() = EditEntryPreview(PreviewEntry)

/** The longest status, a long title and no known length. */
@FormFactorPreviews
@Composable
internal fun EditEntryRewatchingPreview() = EditEntryPreview(
    PreviewEntry.copy(
        media = PreviewItems[2].media.copy(episodes = null),
        status = MediaListStatus.REPEATING,
    ),
)

/** As narrow as many phones are. The longest status still fits on the line. */
@Preview(widthDp = 384, heightDp = 420)
@Composable
internal fun EditEntryNarrowPreview() = Box(Modifier.requiredWidth(384.dp)) {
    EditEntryPreview(PreviewTitle.copy(status = MediaListStatus.REPEATING))
}

@FormFactorPreviews
@Composable
internal fun EditEntryAddPreview() = EditEntryPreview(PreviewEntry.copy(status = null, score = null))

@FormFactorPreviews
@Composable
internal fun EditEntryLoadingPreview() = EditEntryPreview(EditEntryState.Loading)

@FormFactorPreviews
@Composable
internal fun EditEntryWaitingPreview() {
    CompositionLocalProvider(LocalAniListCountdown provides flowOf(42.seconds)) {
        EditEntryPreview(EditEntryState.Loading)
    }
}

@FormFactorPreviews
@Composable
internal fun EditEntryFailedPreview() = EditEntryPreview(EditEntryState.Failed(LoadFailure.Offline))

@FormFactorPreviews
@Composable
internal fun EditEntryAdultHiddenPreview() = EditEntryPreview(EditEntryState.AdultHidden)

@FormFactorPreviews
@Composable
internal fun EditEntryGuestPreview() = EditEntryPreview(EditEntryState.Guest)

@Composable
internal fun EditEntryPreview(state: EditEntryState) {
    ModalSheetPreviewFrame { EditEntryScreen(state = state, onEvent = {}) }
}
