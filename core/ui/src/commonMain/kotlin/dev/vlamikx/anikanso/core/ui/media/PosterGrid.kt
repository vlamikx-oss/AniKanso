// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.ui.media

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** The least width of a column in a grid of [MediaPoster]s. Large text needs wider ones, or titles end after a word. */
val posterColumnWidth: Dp
    @Composable
    @ReadOnlyComposable
    get() = PosterColumnWidth * LocalDensity.current.fontScale.coerceIn(1f, WIDEST_POSTER)

/** Three posters beside each other on a phone. */
private val PosterColumnWidth = 112.dp

/** How much wider the columns get at most. A phone then has two of them. */
private const val WIDEST_POSTER = 1.5f
