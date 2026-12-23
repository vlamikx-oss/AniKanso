// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.data

import dev.vlamikx.anikanso.core.common.Lane
import dev.vlamikx.anikanso.core.database.LibraryEntryEntity
import dev.vlamikx.anikanso.core.model.MediaCard
import dev.vlamikx.anikanso.core.model.MediaType

/**
 * What the library Feature asks AniList for, always as the Viewer: a Guest gets no private entry. [ApolloLibraryRemoteDataSource] asks it, [SampleLibraryRemoteDataSource]
 * answers in the Offline sample, and [BoundLibraryRemoteDataSource] picks one of them. A failure is an `AppError`.
 */
internal interface LibraryRemoteDataSource {

    /**
     * The [chunk] of the Viewer's whole Library of one [type], the first being 1. An entry comes once for each list it
     * is in. One that is hidden from status lists and in no Custom list doesn't come at all.
     */
    suspend fun chunk(viewerId: Int, type: MediaType, chunk: Int, lane: Lane = Lane.Now): Result<LibraryChunk>

    /** The Viewer's entries of these media, at most [MAX_ENTRIES_OF], whichever lists they are in. */
    suspend fun entriesOf(viewerId: Int, mediaIds: List<Int>, lane: Lane = Lane.Now): Result<FoundEntries>

    companion object {
        /** How many media one request can ask about: AniList's page. */
        const val MAX_ENTRIES_OF = 50
    }
}

/** An entry with all that comes with it, which goes to several tables. */
internal data class RemoteLibraryEntry(
    val entry: LibraryEntryEntity,
    val media: MediaCard,
    val synonyms: List<String>,
    /** The names of the Custom lists it is in. */
    val customLists: Set<String>,
)

internal data class LibraryChunk(val entries: List<RemoteLibraryEntry>, val hasNext: Boolean)

/**
 * The [entries] that AniList has. [mediaIds] are the media of all of them, those the app can't read too, such as one
 * with a status it doesn't know: they aren't gone.
 */
internal data class FoundEntries(val entries: List<RemoteLibraryEntry>, val mediaIds: Set<Int>)
