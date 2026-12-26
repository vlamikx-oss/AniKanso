// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.media.presentation

/**
 * The tags that tests find this Feature's elements by, named `<feature>-<element>`. No user sees them, so they aren't
 * string resources.
 */
internal object TestTags {
    const val SCREEN = "media-screen"

    /** The cover of the page, once there is one. */
    const val COVER = "media-cover"

    const val BANNER = "media-banner"

    /** The card of the characters, also while they load. */
    const val CHARACTERS = "media-characters"

    /** A character in their row. */
    const val CHARACTER = "media-character"
}
