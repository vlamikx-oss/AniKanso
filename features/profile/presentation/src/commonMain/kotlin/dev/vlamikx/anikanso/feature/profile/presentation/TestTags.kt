// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.profile.presentation

/**
 * The tags that tests and the smoke test's flow, `.maestro/smoke.yaml`, find this Feature's elements by, named
 * `<feature>-<element>`. No user sees them, so they aren't string resources.
 */
internal object TestTags {
    const val SCREEN = "profile-screen"

    /** The gear. */
    const val OPEN_SETTINGS = "profile-open-settings"

    const val STATS_SCREEN = "profile-stats-screen"

    /** A row of a list of the Stats. */
    const val STATS_ITEM = "profile-stats-item"
}
