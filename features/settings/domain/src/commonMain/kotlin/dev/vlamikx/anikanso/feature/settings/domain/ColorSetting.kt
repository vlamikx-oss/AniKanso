// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.settings.domain

/** Where the app's colours come from, as the user picked it (ADR-0074), in the order the settings offer them. */
enum class ColorSetting {
    /** The colours of the wallpaper. Where the app can't have them, which is everywhere but Android, [Vermilion]. */
    Wallpaper,

    /** The app's own colour. */
    Vermilion,
    Red,
    Orange,
    Yellow,
    Green,
    Teal,
    Blue,
    Purple,
    Pink,
}
