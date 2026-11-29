// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.designsystem.theme

/** Whether the app is light, dark, or follows the system theme. */
enum class ThemeMode {
    System,
    Light,
    Dark,
    ;

    /**
     * Whether this mode draws the app dark. [systemDark] is the system theme, or null when the app can't read it,
     * which is common on Linux. "System" is then light, and the in-app choice is the dependable control (ADR-0048).
     */
    fun isDark(systemDark: Boolean?): Boolean = when (this) {
        System -> systemDark ?: false
        Light -> false
        Dark -> true
    }
}
