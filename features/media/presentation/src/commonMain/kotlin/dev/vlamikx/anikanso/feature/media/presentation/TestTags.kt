// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.media.presentation

/**
 * The tags that tests, the smoke test's flow, `.maestro/smoke.yaml`, and the journeys of `:baselineprofile` find this
 * Feature's elements by, named `<feature>-<element>`. No user sees them, so they aren't string resources.
 */
internal object TestTags {
    const val SCREEN = "media-screen"

    /** The card with the Library entry, or with how to add one. */
    const val ENTRY = "media-entry"

    /** The cover of the page, once there is one. */
    const val COVER = "media-cover"

    const val BANNER = "media-banner"

    /** The card of the characters, also while they load. */
    const val CHARACTERS = "media-characters"

    /** A character in their row. */
    const val CHARACTER = "media-character"

    /** A Recommendation in their row, the last one of the page. */
    const val RECOMMENDATION = "media-recommendation"

    /** The whole list of a title's characters, staff, relations or Recommendations. */
    const val LIST_SCREEN = "media-list-screen"

    /** A person or a title in it. */
    const val LIST_ITEM = "media-list-item"
}
