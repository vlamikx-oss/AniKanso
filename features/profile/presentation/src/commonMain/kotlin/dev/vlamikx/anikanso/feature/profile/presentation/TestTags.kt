// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.profile.presentation

/**
 * The tags that tests and the smoke test's flow, `.maestro/smoke.yaml`, find this Feature's elements by, named
 * `<feature>-<element>`. No user sees them, so they aren't string resources.
 */
internal object TestTags {
    const val SCREEN = "profile-screen"

    const val BANNER = "profile-banner"

    const val AVATAR = "profile-avatar"

    /** The gear. */
    const val OPEN_SETTINGS = "profile-open-settings"

    /** The row that opens the Favourites. */
    const val OPEN_FAVOURITES = "profile-open-favourites"

    const val FAVOURITES_SCREEN = "profile-favourites-screen"

    /** Each Favourite in the open tab. */
    const val FAVOURITE = "profile-favourite"

    const val STATS_SCREEN = "profile-stats-screen"

    /** A row of a list of the Stats. */
    const val STATS_ITEM = "profile-stats-item"
}
