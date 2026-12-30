// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.domain

/** Where a Library entry shows besides under its status, and to whom. */
data class EntryListing(
    /** Every Custom list that the Viewer has for this type of media, in their order. */
    val customLists: List<CustomListChoice>,
    /** Whether it is left out of the status tabs, so that in the Library only its Custom lists and the search show it. */
    val hidden: Boolean,
    /** Whether nobody but the Viewer sees it on AniList. */
    val private: Boolean,
)

/** The Custom list called [name], and whether the entry [isIn] it. */
data class CustomListChoice(val name: String, val isIn: Boolean)

/** What the Viewer changes of an [EntryListing]. */
sealed interface ListingChange {

    /** Puts the entry in the Custom list called [name], or takes it out. */
    data class CustomList(val name: String, val isIn: Boolean) : ListingChange

    data class Hidden(val hidden: Boolean) : ListingChange

    data class Private(val private: Boolean) : ListingChange
}
