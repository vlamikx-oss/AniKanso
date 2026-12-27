// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.credits.presentation

import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.requireLayoutCoordinates
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.relocation.BringIntoViewModifierNode
import androidx.compose.ui.relocation.bringIntoView

/**
 * For what a list keeps at its top. While it [is there][isPinned], what is focused in it is in view already. Without
 * this the list tries to scroll to it, and as scrolling doesn't move it, runs all the way back to where it belongs.
 */
internal fun Modifier.inViewWhilePinned(isPinned: () -> Boolean): Modifier = this then PinnedInViewElement(isPinned)

private data class PinnedInViewElement(private val isPinned: () -> Boolean) : ModifierNodeElement<PinnedInViewNode>() {
    override fun create() = PinnedInViewNode(isPinned)

    override fun update(node: PinnedInViewNode) {
        node.isPinned = isPinned
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "inViewWhilePinned"
    }
}

private class PinnedInViewNode(var isPinned: () -> Boolean) :
    Modifier.Node(),
    BringIntoViewModifierNode {

    override suspend fun bringIntoView(childCoordinates: LayoutCoordinates, boundsProvider: () -> Rect?) {
        if (isPinned()) return
        bringIntoView {
            if (!isAttached || !childCoordinates.isAttached) return@bringIntoView null
            val inside = requireLayoutCoordinates().localBoundingBoxOf(childCoordinates, clipBounds = false)
            boundsProvider()?.translate(inside.topLeft)
        }
    }
}
