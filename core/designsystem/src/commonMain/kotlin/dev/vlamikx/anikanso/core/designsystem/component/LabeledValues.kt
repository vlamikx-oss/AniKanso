// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

@file:OptIn(ExperimentalGridApi::class)

package dev.vlamikx.anikanso.core.designsystem.component

import androidx.compose.foundation.layout.ExperimentalGridApi
import androidx.compose.foundation.layout.Grid
import androidx.compose.foundation.layout.GridTrackSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import kotlinx.collections.immutable.ImmutableList

/** One line of [LabeledValues]. */
@Immutable
data class LabeledValue(val label: String, val value: String)

/**
 * Facts as a two-column table: labels on the start side, values beside them. The label column is as wide as the
 * widest label, so it fits any language and font size.
 */
@Composable
fun LabeledValues(items: ImmutableList<LabeledValue>, modifier: Modifier = Modifier) {
    val spacing = AniKansoTheme.spacing
    Grid(
        config = {
            column(GridTrackSize.Auto)
            column(1.fr)
            gap(row = spacing.small, column = spacing.medium)
        },
        modifier = modifier,
    ) {
        items.forEach { item ->
            Text(
                text = item.label,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(text = item.value, style = MaterialTheme.typography.bodyMedium)
        }
    }
}
