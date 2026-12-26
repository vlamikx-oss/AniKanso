// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.designsystem.component

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size

/** How far a picture of the size [picture] is zoomed into, and moved, in a window of the size [window]. */
@Stable
internal class PictureZoom {
    var scale by mutableFloatStateOf(1f)
        private set

    /** From where the picture is centred. */
    var offset by mutableStateOf(Offset.Zero)
        private set

    var window = Size.Zero
    var picture = Size.Zero

    /** Moves by [pan] and zooms [times], so that what is at [point] of the window stays there. */
    fun change(point: Offset, pan: Offset, times: Float) {
        val before = scale
        scale = (scale * times).coerceIn(1f, MAX_SCALE)
        val fromCentre = point - Offset(window.width / 2, window.height / 2)
        offset = ((offset - fromCentre) * (scale / before) + fromCentre + pan).withinEdges()
    }

    /** Zooms in to [point], or all the way out. */
    fun toggle(point: Offset) = change(point, Offset.Zero, if (scale > 1f) 1f / scale else DOUBLE_TAP_SCALE)

    /** An edge of the picture never goes further in than that of the window, and what fits stays centred. */
    private fun Offset.withinEdges(): Offset {
        if (picture.isEmpty()) return Offset.Zero
        val fitted = picture * minOf(window.width / picture.width, window.height / picture.height) * scale
        val x = ((fitted.width - window.width) / 2).coerceAtLeast(0f)
        val y = ((fitted.height - window.height) / 2).coerceAtLeast(0f)
        return Offset(this.x.coerceIn(-x, x), this.y.coerceIn(-y, y))
    }
}

private const val MAX_SCALE = 6f
private const val DOUBLE_TAP_SCALE = 2.5f
