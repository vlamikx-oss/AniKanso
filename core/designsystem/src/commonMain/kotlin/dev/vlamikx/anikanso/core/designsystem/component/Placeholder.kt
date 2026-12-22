// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import dev.vlamikx.anikanso.core.designsystem.preview.AniKansoPreview
import dev.vlamikx.anikanso.core.designsystem.preview.FormFactorPreviews
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme

/**
 * One block of an item that is still loading. Give it the size, through [modifier], and the [shape] of what will be
 * there: a cover's own, and by default the rounded bar of a line of text. An item's placeholder is a few of these laid
 * out as the item is, so nothing moves once it has loaded.
 */
@Composable
fun Placeholder(modifier: Modifier = Modifier, shape: Shape = CircleShape) {
    Box(modifier.background(MaterialTheme.colorScheme.surfaceContainerHighest, shape))
}

/** Blocks in the shape of a card, a compact row and posters. */
@FormFactorPreviews
@Composable
internal fun PlaceholderPreview() {
    AniKansoPreview {
        Surface(Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier.padding(AniKansoTheme.spacing.medium),
                verticalArrangement = Arrangement.spacedBy(AniKansoTheme.spacing.medium),
            ) {
                repeat(2) { CardPlaceholder() }
                repeat(2) { CompactPlaceholder() }
                Row(horizontalArrangement = Arrangement.spacedBy(AniKansoTheme.spacing.medium)) {
                    repeat(2) { PosterPlaceholder() }
                }
            }
        }
    }
}

@Composable
private fun CardPlaceholder() {
    Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Placeholder(Modifier.size(72.dp, 104.dp), RoundedCornerShape(AniKansoTheme.sizes.coverCorner))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Placeholder(Modifier.fillMaxWidth(fraction = 0.8f).height(14.dp))
                Placeholder(Modifier.fillMaxWidth(fraction = 0.4f).height(10.dp))
                Placeholder(Modifier.padding(top = 22.dp).fillMaxWidth().height(6.dp))
                Placeholder(Modifier.size(60.dp, 10.dp))
            }
        }
    }
}

@Composable
private fun CompactPlaceholder() {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Placeholder(Modifier.size(40.dp, 56.dp), MaterialTheme.shapes.extraSmall)
        Column(verticalArrangement = Arrangement.spacedBy(AniKansoTheme.spacing.small)) {
            Placeholder(Modifier.size(200.dp, 12.dp))
            Placeholder(Modifier.size(110.dp, 10.dp))
        }
    }
}

@Composable
private fun PosterPlaceholder() {
    val width = AniKansoTheme.sizes.posterWidth
    Column(verticalArrangement = Arrangement.spacedBy(AniKansoTheme.spacing.small)) {
        Placeholder(Modifier.width(width).height(width * 3 / 2), MaterialTheme.shapes.medium)
        Placeholder(Modifier.size(80.dp, 12.dp))
    }
}
