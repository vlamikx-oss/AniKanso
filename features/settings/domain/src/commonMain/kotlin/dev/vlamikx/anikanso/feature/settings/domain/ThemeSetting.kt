// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.settings.domain

/** Whether the app is light or dark, as the user picked it. */
enum class ThemeSetting {
    /** The system's theme. Where the app can't read it, which is common on Linux, light (ADR-0048). */
    System,
    Light,
    Dark,
}
