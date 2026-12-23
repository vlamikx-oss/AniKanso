// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.ui.media

import androidx.compose.foundation.focusable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import dev.vlamikx.anikanso.core.designsystem.component.ClickableSurface

/**
 * An item that a click opens. With a null [onClick] there is nothing to open, but the keyboard still reaches the item,
 * so that it can walk through its list.
 */
@Composable
internal fun OpenableArea(onClick: (() -> Unit)?, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    if (onClick != null) {
        ClickableSurface(onClick, modifier, content = content)
    } else {
        val interactions = remember { MutableInteractionSource() }
        Box(
            modifier
                .focusable(interactionSource = interactions)
                .indication(interactions, ripple())
                .semantics(mergeDescendants = true) {},
        ) { content() }
    }
}
