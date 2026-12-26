// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.domain

import dev.vlamikx.anikanso.core.model.MediaCard
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.ScoreFormat
import dev.vlamikx.anikanso.core.model.TitleLanguage

/** A tab of the Library: the entries with a status, or the ones in a Custom list. */
sealed interface LibraryTab {

    /** The entries with this [status], without the ones that only their Custom lists show. */
    data class Status(val status: MediaListStatus) : LibraryTab

    /** The entries in the Custom list [name], whatever their status. */
    data class CustomList(val name: String) : LibraryTab
}

/** A [tab] and how many entries it has. */
data class TabCount(val tab: LibraryTab, val count: Int)

/** The Library of one type with one tab open. */
data class LibraryPage(
    /**
     * The status tabs and then the Custom lists, each in its order. The ones without an entry are left out, except the
     * first. There is none when the Library has nothing of the type, nor in a search.
     */
    val tabs: List<TabCount>,
    /** The open one of the [tabs]. Null when there is none, as in a search. */
    val selected: LibraryTab?,
    /** What the open tab or the search lists, in its order. */
    val rows: List<LibraryRow>,
    val titleLanguage: TitleLanguage,
    val scoreFormat: ScoreFormat,
)

/** A Library entry as a tab lists it. */
data class LibraryRow(
    val media: MediaCard,
    val status: MediaListStatus,
    val progress: Int,
    /** From 0 to 100, where 0 is unscored. */
    val scoreRaw: Int,
    /** How many episodes of an airing anime have aired so far. Null when that's unknown. */
    val airedEpisodes: Int?,
)

/** The order of the status tabs and of every choice of a status, whatever order the Viewer gave the lists on AniList. */
val StatusOrder: List<MediaListStatus> = listOf(
    MediaListStatus.CURRENT,
    MediaListStatus.REPEATING,
    MediaListStatus.PLANNING,
    MediaListStatus.COMPLETED,
    MediaListStatus.PAUSED,
    MediaListStatus.DROPPED,
)
