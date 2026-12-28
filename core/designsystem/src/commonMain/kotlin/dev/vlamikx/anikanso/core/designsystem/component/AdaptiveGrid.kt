// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import dev.vlamikx.anikanso.core.designsystem.preview.AniKansoPreview
import dev.vlamikx.anikanso.core.designsystem.preview.FormFactorPreviews
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme

/**
 * A scrolling grid with as many equal columns as fit at [minColumnWidth]: with the default, one on a phone and two in a
 * window of 840 dp beside the navigation rail. Its gaps, and its margins unless [contentPadding] says otherwise, are
 * the standard ones. Rows that are low can be closer, with [lineGap]. [content] adds the items, and gives a header the
 * whole width with `GridItemSpan(maxLineSpan)`.
 */
@Composable
fun AdaptiveGrid(
    modifier: Modifier = Modifier,
    minColumnWidth: Dp = AniKansoTheme.sizes.minColumnWidth,
    state: LazyGridState = rememberLazyGridState(),
    contentPadding: PaddingValues = PaddingValues(AniKansoTheme.spacing.medium),
    lineGap: Dp = AniKansoTheme.spacing.medium,
    content: LazyGridScope.() -> Unit,
) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minColumnWidth),
        modifier = modifier,
        state = state,
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(lineGap),
        horizontalArrangement = Arrangement.spacedBy(AniKansoTheme.spacing.medium),
        content = content,
    )
}

@FormFactorPreviews
@Composable
internal fun AdaptiveGridPreview() {
    AniKansoPreview {
        Surface(Modifier.fillMaxSize()) {
            AdaptiveGrid {
                items(PreviewTitles) { title ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(MaterialTheme.colorScheme.surfaceContainerLow),
                    ) {
                        Text(title, Modifier.padding(AniKansoTheme.spacing.large))
                    }
                }
            }
        }
    }
}

private val PreviewTitles = List(PREVIEW_TITLE_COUNT) { "Title ${it + 1}" }
private const val PREVIEW_TITLE_COUNT = 7
