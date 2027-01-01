// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.ui.media

import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.semantics.semantics
import dev.vlamikx.anikanso.core.designsystem.component.ClickableSurface
import dev.vlamikx.anikanso.core.designsystem.component.ContextMenuItem
import dev.vlamikx.anikanso.core.designsystem.component.RippleOver
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

/**
 * An item that a click opens, with a [contextMenu] if that has items, and [longPress] as
 * [ClickableSurface] has it. With neither the item does nothing, but the keyboard still reaches it, so that it can walk
 * through its list. What shows that the mouse or the keyboard is on it has the [shape].
 */
@Composable
internal fun OpenableArea(
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    contextMenu: ImmutableList<ContextMenuItem> = persistentListOf(),
    longPress: ContextMenuItem? = null,
    shape: Shape = RectangleShape,
    content: @Composable () -> Unit,
) {
    if (onClick != null || contextMenu.isNotEmpty()) {
        ClickableSurface(
            onClick = onClick,
            modifier = modifier,
            contextMenu = contextMenu,
            longPress = longPress,
            shape = shape,
            content = content,
        )
    } else {
        val interactions = remember { MutableInteractionSource() }
        Box(
            modifier
                .focusable(interactionSource = interactions)
                .semantics(mergeDescendants = true) {},
        ) {
            content()
            RippleOver(interactions, shape)
        }
    }
}
