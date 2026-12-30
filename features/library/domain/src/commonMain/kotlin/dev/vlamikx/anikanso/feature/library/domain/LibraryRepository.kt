// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.domain

import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.TitleLanguage
import kotlinx.coroutines.flow.Flow

/** The Viewer's Library as this device has it. Reading it sends no request: a Sync brings what changed. */
interface LibraryRepository {

    /** The language that the Viewer reads titles in, now and each time it changes. */
    val titleLanguage: Flow<TitleLanguage>

    /**
     * The Library of the [type] with [tab] open, or with the first tab when that one isn't there, now and each time it
     * changes. Null until the Library has been fetched once.
     *
     * The rows are ordered by [sort]. With [held], the media of the rows as they were read before, the [tab] keeps those
     * rows and their order instead: one whose status is another now stays, and one that joined the tab is left out. One
     * that was hidden from a status tab, taken out of a Custom list or removed from the Library goes. The tab stays too,
     * even once it is empty.
     */
    fun page(
        type: MediaType,
        tab: LibraryTab?,
        sort: LibrarySort = LibrarySort(),
        held: List<Int>? = null,
    ): Flow<LibraryPage?>

    /**
     * Every entry of the [type] that [search] finds, whatever its status and lists, as the rows of a page without tabs.
     * It is null until the Library has been fetched once, and [sort] and [held] are as for [page].
     */
    fun search(
        type: MediaType,
        search: LibrarySearch,
        sort: LibrarySort = LibrarySort(),
        held: List<Int>? = null,
    ): Flow<LibraryPage?>

    /** Every genre that the Library's media of the [type] have, by AniList's English names, from A to Z. */
    fun genres(type: MediaType): Flow<List<String>>
}
