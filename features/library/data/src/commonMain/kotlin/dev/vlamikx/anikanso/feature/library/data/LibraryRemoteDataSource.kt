// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.data

import dev.vlamikx.anikanso.core.common.Lane
import dev.vlamikx.anikanso.core.database.AiringScheduleEntity
import dev.vlamikx.anikanso.core.database.LibraryEntryEntity
import dev.vlamikx.anikanso.core.database.PendingField
import dev.vlamikx.anikanso.core.model.MediaCard
import dev.vlamikx.anikanso.core.model.MediaType
import kotlin.time.Instant

/**
 * What the library Feature asks AniList for, as the Viewer where it's about entries: a Guest gets no private one.
 * [ApolloLibraryRemoteDataSource] asks it, [SampleLibraryRemoteDataSource] answers in the Offline sample, and
 * [BoundLibraryRemoteDataSource] picks one of them. A failure is an `AppError`.
 */
internal interface LibraryRemoteDataSource {

    /**
     * The [chunk] of the Viewer's whole Library of one [type], the first being 1. An entry comes once for each list it
     * is in. One that is hidden from status lists and in no Custom list doesn't come at all.
     */
    suspend fun chunk(viewerId: Int, type: MediaType, chunk: Int, lane: Lane = Lane.Now): Result<LibraryChunk>

    /** The Viewer's entries of these media, at most [PER_PAGE], whichever lists they are in. */
    suspend fun entriesOf(viewerId: Int, mediaIds: List<Int>, lane: Lane = Lane.Now): Result<FoundEntries>

    /**
     * The [page] of the Viewer's entries of both types, the last changed first, whichever lists they are in. The first
     * is 1, and AniList gives none after [MAX_PAGES].
     */
    suspend fun page(viewerId: Int, page: Int, lane: Lane = Lane.Now): Result<LibraryPage>

    /** The card of the media [mediaId], which needn't be in the Library. */
    suspend fun media(mediaId: Int, lane: Lane = Lane.Now): Result<MediaCard>

    /**
     * The [page] of the episodes of these anime that air [from] then and before [until], the first to air first. The
     * first page is 1, with at most [PER_PAGE] episodes, and AniList gives none after [MAX_PAGES].
     */
    suspend fun airing(
        mediaIds: List<Int>,
        from: Instant,
        until: Instant,
        page: Int,
        lane: Lane = Lane.Now,
    ): Result<AiringPage>

    /** Sends the edit, and gives the entry as AniList has it after that. */
    suspend fun save(edit: EntrySave, lane: Lane = Lane.Now): Result<RemoteLibraryEntry>

    /** Deletes the entry [entryId], which is not the media's id. */
    suspend fun delete(entryId: Int, lane: Lane = Lane.Now): Result<Unit>

    companion object {
        /** AniList's page: how many entries one request gives, and so how many media one can ask about. */
        const val PER_PAGE = 50

        /** How deep AniList's pages go: 5,000 entries. */
        const val MAX_PAGES = 100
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

/** The [entries] of one page that the app can read, the last changed first. */
internal data class LibraryPage(val entries: List<RemoteLibraryEntry>, val hasNext: Boolean)

/** The [episodes] of one page, the first to air first. */
internal data class AiringPage(val episodes: List<AiringScheduleEntity>, val hasNext: Boolean)

/**
 * The [entries] that AniList has. [mediaIds] are the media of all of them, those the app can't read too, such as one
 * with a status it doesn't know: they aren't gone.
 */
internal data class FoundEntries(val entries: List<RemoteLibraryEntry>, val mediaIds: Set<Int>)

/**
 * The [fields] of the [entry] to change on AniList, which leaves the others as they are. Without an [entryId] AniList
 * goes by the media, and adds an entry of it when there is none.
 */
internal data class EntrySave(val entryId: Int?, val entry: EditableEntry, val fields: Set<PendingField>)
