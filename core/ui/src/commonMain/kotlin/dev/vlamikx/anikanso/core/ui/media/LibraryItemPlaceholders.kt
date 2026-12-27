// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.ui.media

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.plus
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.unit.dp
import dev.vlamikx.anikanso.core.designsystem.component.AdaptiveGrid
import dev.vlamikx.anikanso.core.designsystem.component.Placeholder
import dev.vlamikx.anikanso.core.designsystem.preview.AniKansoPreview
import dev.vlamikx.anikanso.core.designsystem.preview.FormFactorPreviews
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.model.ListLayout
import dev.vlamikx.anikanso.core.ui.LoadingMessage
import dev.vlamikx.anikanso.core.ui.LocalAniListCountdown

/** What a [StandardItem] leaves room for while its list is loading. */
@Composable
fun StandardItemPlaceholder(modifier: Modifier = Modifier) {
    Surface(modifier, MaterialTheme.shapes.large, MaterialTheme.colorScheme.surfaceContainerLow) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(ItemGap),
            horizontalArrangement = Arrangement.spacedBy(ItemGap),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Placeholder(Modifier.size(StandardCoverSize), RoundedCornerShape(AniKansoTheme.sizes.coverCorner))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(ItemGap)) {
                Placeholder(Modifier.fillMaxWidth(fraction = 0.8f).height(14.dp))
                Placeholder(Modifier.fillMaxWidth(fraction = 0.4f).height(10.dp))
                Placeholder(Modifier.fillMaxWidth().height(6.dp))
                Placeholder(Modifier.size(width = 60.dp, height = 10.dp))
            }
        }
    }
}

/** What a [CompactItem] leaves room for while its list is loading. */
@Composable
fun CompactItemPlaceholder(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(ItemGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Placeholder(Modifier.size(CompactCoverSize), RoundedCornerShape(AniKansoTheme.sizes.coverCorner))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(AniKansoTheme.spacing.small)) {
            Placeholder(Modifier.fillMaxWidth(fraction = 0.7f).height(12.dp))
            Placeholder(Modifier.fillMaxWidth(fraction = 0.4f).height(10.dp))
        }
    }
}

/**
 * What a list of Library entries in this [layout] shows while it is loading: placeholders, or the time left while AniList
 * asks the app to wait.
 */
@Composable
fun LoadingLibraryItems(layout: ListLayout, contentPadding: PaddingValues, modifier: Modifier = Modifier) {
    val wait by LocalAniListCountdown.current.collectAsState(initial = null)
    if (wait != null) {
        LoadingMessage(modifier.padding(contentPadding))
    } else {
        AdaptiveGrid(
            // A screen reader hears that something is loading, once.
            modifier = modifier
                .fillMaxSize()
                .clearAndSetSemantics { progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate },
            contentPadding = contentPadding + PaddingValues(AniKansoTheme.spacing.medium),
        ) {
            items(MORE_THAN_FIT) {
                when (layout) {
                    ListLayout.Standard -> StandardItemPlaceholder()
                    ListLayout.Compact -> CompactItemPlaceholder()
                }
            }
        }
    }
}

/** In any window. */
private const val MORE_THAN_FIT = 30

@FormFactorPreviews
@Composable
internal fun LibraryItemPlaceholdersPreview() {
    AniKansoPreview {
        Surface(Modifier.fillMaxSize()) {
            AdaptiveGrid {
                items(PLACEHOLDERS) { StandardItemPlaceholder() }
                items(PLACEHOLDERS) { CompactItemPlaceholder() }
            }
        }
    }
}

private const val PLACEHOLDERS = 4
