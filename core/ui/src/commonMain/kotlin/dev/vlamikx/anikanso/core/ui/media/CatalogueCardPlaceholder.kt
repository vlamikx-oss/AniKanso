// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.ui.media

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import dev.vlamikx.anikanso.core.designsystem.component.Placeholder
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.model.ListLayout

/** What a [CatalogueCard] leaves room for while its list is loading. */
@Composable
fun CatalogueCardPlaceholder(layout: ListLayout, modifier: Modifier = Modifier) {
    when (layout) {
        ListLayout.Standard -> ItemCard(modifier) {
            PlaceholderRow(StandardCoverSize, Modifier.padding(ItemGap)) {
                Placeholder(Modifier.fillMaxWidth(fraction = 0.8f).height(14.dp))
                Placeholder(Modifier.fillMaxWidth(fraction = 0.5f).height(10.dp))
                Placeholder(Modifier.fillMaxWidth(fraction = 0.6f).height(10.dp))
            }
        }

        ListLayout.Compact -> PlaceholderRow(CompactCoverSize, modifier) {
            Placeholder(Modifier.fillMaxWidth(fraction = 0.7f).height(12.dp))
            Placeholder(Modifier.fillMaxWidth(fraction = 0.4f).height(10.dp))
        }
    }
}

@Composable
private fun PlaceholderRow(cover: DpSize, modifier: Modifier = Modifier, lines: @Composable () -> Unit) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(ItemGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Placeholder(Modifier.size(cover), RoundedCornerShape(AniKansoTheme.sizes.coverCorner))
        Column(verticalArrangement = Arrangement.spacedBy(AniKansoTheme.spacing.small)) { lines() }
    }
}
