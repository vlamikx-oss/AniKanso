// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.ui.media

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp

// What the items of the Library and those of the catalogue have in common, in each list layout.

/** The card that an item of the Standard layout is on. */
@Composable
internal fun ItemCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        content = content,
    )
}

/** Between the parts of an item, and inside its card. */
internal val ItemGap = 12.dp

internal val StandardCoverSize = DpSize(width = 72.dp, height = 104.dp)
internal val CompactCoverSize = DpSize(width = 40.dp, height = 56.dp)
