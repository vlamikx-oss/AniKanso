// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.home.presentation

import androidx.compose.runtime.Composable
import dev.vlamikx.anikanso.core.designsystem.preview.FormFactorPreviews
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.feature.home.domain.HomeSection
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableList

/** Every row of a section that is longer than its first rows. */
@FormFactorPreviews
@Composable
internal fun HomeUnfoldedPreview() =
    HomePreview(PreviewPage.copy(unfolded = persistentSetOf(HomeSection.ContinueWatching)))

/** The Viewer reads and watches nothing that airs: one block, with one section. */
@FormFactorPreviews
@Composable
internal fun HomeOneBlockPreview() = HomePreview(
    PreviewPage.copy(
        content = HomeContent.Loaded(persistentListOf(ShownSection(HomeSection.ContinueReading, PreviewManga))),
    ),
)

/** One row has been completed and one is Caught up. Both keep their places, while the changes wait to sync. */
@FormFactorPreviews
@Composable
internal fun HomeHeldRowsPreview() = HomePreview(
    PreviewPage.copy(
        waitingChanges = 2,
        content = HomeContent.Loaded(
            PreviewSections.map { section ->
                section.copy(
                    items = section.items.map { item ->
                        when (item.media.title.romaji) {
                            "The Lantern Keeper’s Apprentice" -> item.copy(progress = 10)

                            "Snow on the Signal Tower" ->
                                item.copy(status = MediaListStatus.COMPLETED, progress = 25, showStatus = true)

                            else -> item
                        }
                    }.toImmutableList(),
                )
            }.toImmutableList(),
        ),
    ),
)
