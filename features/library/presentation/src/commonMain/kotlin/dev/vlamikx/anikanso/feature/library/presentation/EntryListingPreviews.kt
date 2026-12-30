// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.presentation

import androidx.compose.runtime.Composable
import dev.vlamikx.anikanso.core.designsystem.preview.FormFactorPreviews
import dev.vlamikx.anikanso.feature.library.domain.CustomListChoice
import kotlinx.collections.immutable.persistentListOf

/** More Custom lists than fit on a line, one with a long name, for an entry that is in two. */
@FormFactorPreviews
@Composable
internal fun EditEntryListsPreview() = EditEntryPreview(
    PreviewEntry.copy(
        listing = ListingState(
            persistentListOf(
                CustomListChoice("Rainy evenings", isIn = true),
                CustomListChoice("Watch with Mum", isIn = false),
                CustomListChoice("The ones that everybody has to see before the next season comes out", isIn = true),
                CustomListChoice("2019", isIn = false),
            ),
        ),
    ),
)

/** Hidden, for a Viewer without Custom lists. */
@FormFactorPreviews
@Composable
internal fun EditEntryHiddenPreview() =
    EditEntryPreview(PreviewEntry.copy(listing = ListingState(canHide = true, hidden = true)))

@FormFactorPreviews
@Composable
internal fun EditEntryPrivatePreview() = EditEntryPreview(
    PreviewEntry.copy(
        listing = ListingState(persistentListOf(CustomListChoice("Rainy evenings", isIn = false)), private = true),
    ),
)
