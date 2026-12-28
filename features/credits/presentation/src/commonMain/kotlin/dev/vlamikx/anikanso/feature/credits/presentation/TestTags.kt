// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.credits.presentation

/**
 * The tags that tests find this Feature's elements by, named `<feature>-<element>`. No user sees them, so they aren't
 * string resources.
 */
internal object TestTags {
    const val CHARACTER_SCREEN = "credits-character-screen"
    const val STAFF_SCREEN = "credits-staff-screen"
    const val STUDIO_SCREEN = "credits-studio-screen"
    const val PORTRAIT = "credits-portrait"

    /** The tabs of a page. */
    const val INFO_TAB = "credits-info-tab"
    const val MEDIA_TAB = "credits-media-tab"
    const val CHARACTERS_TAB = "credits-characters-tab"

    /** The card with what is known of a person. */
    const val INFO = "credits-info"

    /** Each of a person's titles. */
    const val MEDIA_ITEM = "credits-media-item"

    /** Each character that a staff member plays. */
    const val CHARACTER_ITEM = "credits-character-item"
}
