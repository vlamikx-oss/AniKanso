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
import androidx.compose.ui.unit.dp
import dev.vlamikx.anikanso.core.designsystem.component.Placeholder
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.model.ListLayout

/** What a [CatalogueCard] leaves room for while its list is loading. */
@Composable
fun CatalogueCardPlaceholder(layout: ListLayout, modifier: Modifier = Modifier) {
    when (layout) {
        ListLayout.Standard -> StandardCardPlaceholder(modifier)
        ListLayout.Compact -> CompactItemPlaceholder(modifier)
    }
}

/** Without the progress that a [StandardItemPlaceholder] has. */
@Composable
private fun StandardCardPlaceholder(modifier: Modifier = Modifier) {
    ItemCard(modifier) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(ItemGap),
            horizontalArrangement = Arrangement.spacedBy(ItemGap),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Placeholder(Modifier.size(StandardCoverSize), RoundedCornerShape(AniKansoTheme.sizes.coverCorner))
            Column(verticalArrangement = Arrangement.spacedBy(AniKansoTheme.spacing.small)) {
                Placeholder(Modifier.fillMaxWidth(fraction = 0.8f).height(14.dp))
                Placeholder(Modifier.fillMaxWidth(fraction = 0.5f).height(10.dp))
                Placeholder(Modifier.fillMaxWidth(fraction = 0.6f).height(10.dp))
            }
        }
    }
}
