// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.designsystem.theme

/**
 * Material's state layer opacities: how strongly an element is tinted with its content colour while the user
 * interacts with it. Components such as `ClickableSurface` apply them.
 */
object StateLayer {
    const val HOVERED_ALPHA: Float = 0.08f
    const val FOCUSED_ALPHA: Float = 0.10f
    const val PRESSED_ALPHA: Float = 0.10f
}
