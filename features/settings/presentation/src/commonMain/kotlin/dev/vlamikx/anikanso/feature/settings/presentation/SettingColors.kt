// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.settings.presentation

import dev.vlamikx.anikanso.core.designsystem.theme.ColorSource
import dev.vlamikx.anikanso.feature.settings.domain.ColorSetting

/** The design system's name for the colour the user picked, which the page's swatches and the whole app draw with. */
fun ColorSetting.toColorSource(): ColorSource = when (this) {
    ColorSetting.Wallpaper -> ColorSource.Wallpaper
    ColorSetting.Vermilion -> ColorSource.Vermilion
    ColorSetting.Red -> ColorSource.Red
    ColorSetting.Orange -> ColorSource.Orange
    ColorSetting.Yellow -> ColorSource.Yellow
    ColorSetting.Green -> ColorSource.Green
    ColorSetting.Teal -> ColorSource.Teal
    ColorSetting.Blue -> ColorSource.Blue
    ColorSetting.Purple -> ColorSource.Purple
    ColorSetting.Pink -> ColorSource.Pink
}
