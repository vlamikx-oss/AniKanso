// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.presentation

/**
 * The tags that tests, the smoke test's flow, `.maestro/smoke.yaml`, and the journeys of `:baselineprofile` find this
 * Feature's elements by, named `<feature>-<element>`. No user sees them, so they aren't string resources.
 */
internal object TestTags {
    const val SCREEN = "library-screen"
    const val SEARCH_FIELD = "library-search-field"

    /** The switch between anime and manga. */
    const val TYPE_SWITCH = "library-type-switch"

    /** Each status tab and each Custom list. */
    const val TAB = "library-tab"

    /** Each title in the open tab, or that a search found. */
    const val ENTRY = "library-entry"

    /** What is in the sheet that edits an entry. */
    const val EDIT_ENTRY = "library-edit-entry"

    /** In the sheet, the episodes watched or the chapters read, with their − and +. */
    const val EDIT_PROGRESS = "library-edit-progress"

    /** In the sheet, the control of the score. */
    const val EDIT_SCORE = "library-edit-score"
}
