// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.designsystem.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** The widths and corners that several screens share (ADR-0074). Read them through [AniKansoTheme.sizes]. */
@Immutable
data class Sizes(
    /** The narrowest column of a list of titles: one column on a phone, two in a window of 840 dp beside the rail. */
    val minColumnWidth: Dp = 340.dp,
    /** The width of a poster in a row of posters. */
    val posterWidth: Dp = 128.dp,
    /** The corner of a cover, whatever its size. Only a poster is rounder: it has the medium shape. */
    val coverCorner: Dp = 12.dp,
    /** The widest that content which reads as one column gets, such as Profile or a person's page. */
    val maxContentWidth: Dp = 840.dp,
)
