// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.presentation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import dev.vlamikx.anikanso.core.designsystem.preview.AniKansoPreview
import dev.vlamikx.anikanso.core.designsystem.preview.FormFactorPreviews
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.feature.library.domain.LibrarySort
import dev.vlamikx.anikanso.feature.library.domain.LibrarySortKey

/** What the sort menu has in it, on a menu's surface: a preview can't draw a menu that is open. */
@FormFactorPreviews
@Composable
internal fun LibrarySortMenuPreview() {
    AniKansoPreview {
        Surface(Modifier.fillMaxSize()) {
            Box(Modifier.padding(AniKansoTheme.spacing.medium)) {
                Surface(
                    shape = MenuDefaults.shape,
                    color = MenuDefaults.containerColor,
                    shadowElevation = MenuDefaults.ShadowElevation,
                ) {
                    SortChoices(
                        sort = LibrarySort(LibrarySortKey.SCORE, reversed = true),
                        onPick = {},
                        modifier = Modifier.width(IntrinsicSize.Max).verticalScroll(rememberScrollState()),
                    )
                }
            }
        }
    }
}
