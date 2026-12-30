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
import dev.vlamikx.anikanso.core.model.MediaFormat
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.ScoreFormat
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.core.ui.LoadFailure
import dev.vlamikx.anikanso.core.ui.LocalAniListCountdown
import dev.vlamikx.anikanso.feature.library.domain.PartialDate
import dev.vlamikx.anikanso.feature.library.domain.TrackedEntry
import kotlinx.coroutines.flow.flowOf
import kotlinx.datetime.LocalDate
import kotlin.time.Duration.Companion.seconds

internal val PreviewEntry = EditEntryState.Title(
    media = PreviewItems.last().media,
    titleLanguage = TitleLanguage.ROMAJI,
    entry = TrackedEntry.New.copy(
        status = MediaListStatus.CURRENT,
        progress = 9,
        startedOn = PartialDate(year = 2026, month = 1, day = 9),
    ),
    score = ScoreState(ScoreFormat.POINT_10_DECIMAL, shown = 8.5),
    notes = "",
    listing = ListingState(),
    today = LocalDate.parse("2026-01-16"),
)

@FormFactorPreviews
@Composable
internal fun EditEntryScreenPreview() = EditEntryPreview(PreviewEntry)

/** The longest status, a long title, no known length, and dates that AniList knows only a part of. */
@FormFactorPreviews
@Composable
internal fun EditEntryRewatchingPreview() = EditEntryPreview(
    PreviewEntry.copy(
        media = PreviewItems[2].media.copy(episodes = null),
        entry = TrackedEntry(
            status = MediaListStatus.REPEATING,
            progress = 1180,
            progressVolumes = 0,
            rewatches = 1,
            startedOn = PartialDate(year = 2019, month = 3, day = null),
            completedOn = PartialDate(year = 2021, month = null, day = null),
        ),
        notes = "The harbour episodes are the best ones.\nStart again from 380.",
    ),
)

/** As narrow as many phones are. The longest status still fits on the line. */
@Preview(widthDp = 384, heightDp = 640)
@Composable
internal fun EditEntryNarrowPreview() = Box(Modifier.requiredWidth(384.dp)) {
    EditEntryPreview(PreviewEntry.copy(entry = PreviewEntry.entry?.copy(status = MediaListStatus.REPEATING)))
}

/** Chapters beside volumes, and the rereads under them. The notes are nearly as long as they can be. */
@FormFactorPreviews
@Composable
internal fun EditEntryMangaPreview() = EditEntryPreview(
    PreviewEntry.copy(
        media = PreviewEntry.media.copy(
            type = MediaType.MANGA,
            format = MediaFormat.MANGA,
            episodes = null,
            chapters = 142,
            volumes = 18,
        ),
        entry = TrackedEntry(
            status = MediaListStatus.COMPLETED,
            progress = 142,
            progressVolumes = 18,
            rewatches = 2,
            startedOn = PartialDate(year = 2024, month = 11, day = 28),
            completedOn = PartialDate(year = 2025, month = 12, day = 30),
        ),
        notes = "Read it by the sea. ".repeat(n = 290).trim(),
    ),
)

@FormFactorPreviews
@Composable
internal fun EditEntryAddPreview() = EditEntryPreview(PreviewEntry.copy(entry = null, score = null, listing = null))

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
