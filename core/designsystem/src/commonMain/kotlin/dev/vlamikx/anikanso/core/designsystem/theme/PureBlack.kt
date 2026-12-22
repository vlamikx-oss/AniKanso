// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.designsystem.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color

/**
 * This dark scheme with a black background, which an OLED screen doesn't light, and containers that step up from it in
 * neutral greys (ADR-0074). The accents, and the text and icons drawn on the surfaces, stay the scheme's.
 */
internal fun ColorScheme.toPureBlack(): ColorScheme = copy(
    background = Color.Black,
    surface = Color.Black,
    surfaceDim = Color.Black,
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = PureBlackContainerLow,
    surfaceContainer = PureBlackContainer,
    surfaceContainerHigh = PureBlackContainerHigh,
    surfaceContainerHighest = PureBlackContainerHighest,
    surfaceBright = PureBlackBright,
)

private val PureBlackContainerLow = Color(0xFF0B0B0C)
private val PureBlackContainer = Color(0xFF121214)
private val PureBlackContainerHigh = Color(0xFF1A1A1D)
private val PureBlackContainerHighest = Color(0xFF232327)
private val PureBlackBright = Color(0xFF2A2A2E)
