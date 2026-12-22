// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.designsystem.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf

/** How light the app is drawn, whichever colours it has. Light ignores [pureBlack]. */
@Immutable
internal data class ThemeTone(val dark: Boolean, val pureBlack: Boolean) {
    /** [scheme], which is as light or dark as this tone, with Pure black applied where it counts. */
    fun applyTo(scheme: ColorScheme): ColorScheme = if (dark && pureBlack) scheme.toPureBlack() else scheme
}

/** The tone of the [AniKansoTheme] around the content, which [CoverTheme] keeps. */
internal val LocalThemeTone = staticCompositionLocalOf { ThemeTone(dark = false, pureBlack = false) }
