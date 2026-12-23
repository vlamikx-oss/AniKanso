// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.presentation

import androidx.compose.runtime.Composable
import dev.vlamikx.anikanso.core.designsystem.preview.FormFactorPreviews
import dev.vlamikx.anikanso.core.model.MediaListStatus
import kotlinx.collections.immutable.toImmutableList

/** Two rows have left the tab and keep their places until the next visit, while their changes wait to sync. */
@FormFactorPreviews
@Composable
internal fun LibraryChangedRowsPreview() = LibraryPreview(
    PreviewPage.copy(
        waitingChanges = 2,
        content = PreviewWatching.copy(
            items = PreviewItems.mapIndexed { index, item ->
                when (index) {
                    1 -> item.copy(status = MediaListStatus.COMPLETED, showStatus = true)
                    2 -> item.copy(status = MediaListStatus.PAUSED, showStatus = true)
                    else -> item
                }
            }.toImmutableList(),
        ),
    ),
)
