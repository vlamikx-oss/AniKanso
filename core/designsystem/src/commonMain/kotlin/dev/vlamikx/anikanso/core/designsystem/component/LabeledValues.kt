// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.designsystem.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Grid
import androidx.compose.foundation.layout.GridTrackSize
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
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
import kotlinx.collections.immutable.persistentListOf

/** One line of [LabeledValues], whose value is one text, or a few of which each may open something of its own. */
@Immutable
data class LabeledValue(val label: String, val parts: ImmutableList<ValuePart>) {
    constructor(label: String, value: String, onClick: (() -> Unit)? = null) :
        this(label, persistentListOf(ValuePart(value, onClick)))
}

/** A [text] in a [LabeledValue]. One that opens something has an [onClick]. */
@Immutable
data class ValuePart(val text: String, val onClick: (() -> Unit)? = null)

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
            val row = if (item.parts.all { it.onClick == null }) {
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
            FlowRow(horizontalArrangement = Arrangement.spacedBy(spacing.medium)) {
                // The table asks how tall this is before it draws it, and a part that may break counts as narrow then.
                item.parts.forEach { Part(it, Modifier.width(IntrinsicSize.Max).then(row)) }
            }
        }
    }
}

@Composable
private fun Part(part: ValuePart, modifier: Modifier = Modifier) {
    Text(
        text = part.text,
        modifier = part.onClick?.let { onClick ->
            modifier
                .clip(MaterialTheme.shapes.extraSmall)
                .pointerHoverIcon(PointerIcon.Hand)
                .clickable(role = Role.Button, onClick = onClick)
        } ?: modifier,
        color = if (part.onClick == null) Color.Unspecified else MaterialTheme.colorScheme.primary,
        style = MaterialTheme.typography.bodyMedium,
    )
}
