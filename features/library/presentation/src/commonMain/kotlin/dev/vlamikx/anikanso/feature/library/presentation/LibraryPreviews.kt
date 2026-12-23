// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.presentation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import dev.vlamikx.anikanso.core.designsystem.preview.AniKansoPreview
import dev.vlamikx.anikanso.core.designsystem.preview.FormFactorPreviews
import dev.vlamikx.anikanso.core.model.ListLayout
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.ui.LocalAniListCountdown
import dev.vlamikx.anikanso.feature.library.domain.LibraryTab
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.flowOf
import kotlin.time.Duration.Companion.seconds

@FormFactorPreviews
@Composable
internal fun LibraryScreenPreview() = LibraryPreview(PreviewPage)

@FormFactorPreviews
@Composable
internal fun LibraryCompactPreview() = LibraryPreview(PreviewPage.copy(layout = ListLayout.Compact))

@FormFactorPreviews
@Composable
internal fun LibraryCustomListPreview() = LibraryPreview(
    PreviewPage.copy(
        content = PreviewWatching.copy(
            selected = LibraryTab.CustomList(PREVIEW_LIST),
            items = PreviewItems.mapIndexed { index, item ->
                val status = MediaListStatus.entries[index % MediaListStatus.entries.size]
                item.copy(status = status, showStatus = true)
            }.toImmutableList(),
        ),
    ),
)

/** The first tab stays while others have titles. */
@FormFactorPreviews
@Composable
internal fun LibraryEmptyTabPreview() = LibraryPreview(
    PreviewPage.copy(
        type = MediaType.MANGA,
        content = PreviewEmptyTab,
    ),
)

@FormFactorPreviews
@Composable
internal fun LibraryLoadingPreview() = LibraryPreview(PreviewPage.copy(content = LibraryContent.Loading))

@FormFactorPreviews
@Composable
internal fun LibraryWaitingPreview() {
    CompositionLocalProvider(LocalAniListCountdown provides flowOf(42.seconds)) {
        LibraryPreview(PreviewPage.copy(content = LibraryContent.Loading))
    }
}

@FormFactorPreviews
@Composable
internal fun LibraryFailedPreview() = LibraryPreview(PreviewPage.copy(content = LibraryContent.Failed(canRetry = true)))

@FormFactorPreviews
@Composable
internal fun LibraryEmptyPreview() = LibraryPreview(PreviewPage.copy(content = LibraryContent.Empty))

@FormFactorPreviews
@Composable
internal fun LibraryLapsedPreview() = LibraryPreview(PreviewPage.copy(lapsed = true))

@FormFactorPreviews
@Composable
internal fun LibraryGuestPreview() = LibraryPreview(LibraryState.Guest)

@Composable
internal fun LibraryPreview(state: LibraryState) {
    AniKansoPreview { LibraryScreen(state = state, onEvent = {}) }
}
