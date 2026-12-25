// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.designsystem.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Grid
import androidx.compose.foundation.layout.GridTrackSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.semantics.Role
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import kotlinx.collections.immutable.ImmutableList

/** One line of [LabeledValues]. A [value] that opens something has an [onClick]. */
@Immutable
data class LabeledValue(val label: String, val value: String, val onClick: (() -> Unit)? = null)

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
            // Room for a finger, which the rows around it would take. The label keeps beside the value.
            val row = if (item.onClick == null) {
                Modifier
            } else {
                Modifier.heightIn(min = LocalMinimumInteractiveComponentSize.current).wrapContentHeight()
            }
            Text(
                text = item.label,
                modifier = row,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = item.value,
                modifier = item.onClick?.let { onClick ->
                    row
                        .clip(MaterialTheme.shapes.extraSmall)
                        .pointerHoverIcon(PointerIcon.Hand)
                        .clickable(role = Role.Button, onClick = onClick)
                } ?: Modifier,
                color = if (item.onClick == null) Color.Unspecified else MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}
