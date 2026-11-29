// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.designsystem.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * The gaps between and around things, on Material's 4 dp grid. Screens use these instead of their own numbers, so the
 * app's rhythm can change in one place. Read them through [AniKansoTheme.spacing].
 */
@Immutable
data class Spacing(
    /** Between parts of one thing, such as an icon and its label. */
    val extraSmall: Dp = 4.dp,
    /** Between related things, such as lines of a list item. */
    val small: Dp = 8.dp,
    /** The standard margin and gap: around a screen's content and between its sections. */
    val medium: Dp = 16.dp,
    /** Around content that needs room, such as an empty state. */
    val large: Dp = 24.dp,
    val extraLarge: Dp = 32.dp,
)

internal val LocalSpacing = staticCompositionLocalOf { Spacing() }
