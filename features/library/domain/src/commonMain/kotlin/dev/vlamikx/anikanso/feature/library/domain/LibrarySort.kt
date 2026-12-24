// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.domain

/**
 * How the rows of every tab are ordered: [by] in its natural direction, or [reversed]. An entry without the value comes
 * last in both, and entries with the same one go by title and then by their media's id.
 */
data class LibrarySort(val by: LibrarySortKey = LibrarySortKey.LAST_UPDATED, val reversed: Boolean = false) {

    /** Whether the highest or the newest comes first, as it naturally does for all but the titles. */
    val descends: Boolean
        get() = (by != LibrarySortKey.TITLE) != reversed

    /** What picking [key] gives: its natural direction, or the other one when it is what the rows are sorted by. */
    fun picked(key: LibrarySortKey): LibrarySort =
        if (key == by) copy(reversed = !reversed) else LibrarySort(key)
}

/** What the Library can be sorted by, in the order the choices are listed. */
enum class LibrarySortKey {
    /** The change on AniList or in a Pending edit, the newest first. */
    LAST_UPDATED,

    /** The title in the Viewer's title language, from A to Z. */
    TITLE,

    /** The Viewer's score, the highest first. */
    SCORE,

    /** The episodes watched or the chapters read, the highest first. */
    PROGRESS,

    /** When it came into the Library, the newest first. */
    LAST_ADDED,

    /** The day it was started, the newest first. One known only in part counts as the first day it can be. */
    STARTED,

    /** The day it was completed, as for [STARTED]. */
    COMPLETED,
}
