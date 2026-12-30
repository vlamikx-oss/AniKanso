// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.domain

/** What the Viewer sets of a Library entry by itself. The [EntryRules] know what else changes with it. */
sealed interface EntryChange {

    /** This many episodes watched, or chapters read. */
    data class Progress(val count: Int) : EntryChange

    data class Volumes(val count: Int) : EntryChange

    /** Rewatched or reread this often. */
    data class Rewatches(val count: Int) : EntryChange

    /** Null clears the date. */
    data class Started(val on: PartialDate?) : EntryChange

    /** Null clears the date. */
    data class Completed(val on: PartialDate?) : EntryChange
}

/** The most that AniList takes as a count of rewatches or rereads. */
const val MAX_REWATCHES = 1_000

/** The most characters that AniList takes as notes. */
const val MAX_NOTES_LENGTH = 6_000
