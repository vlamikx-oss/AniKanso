// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.data

import dev.vlamikx.anikanso.core.database.LibraryEntryRows
import dev.vlamikx.anikanso.core.database.PendingEditEntity
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/**
 * The entries that were removed while the Viewer is still offered to undo that. The Outbox leaves them alone meanwhile.
 * It is in memory only, so the removals of an app that ended are sent.
 */
@SingleIn(AppScope::class)
@Inject
internal class UndoableRemovals {

    /** What was removed, by its media. Null while it is being removed. */
    private val held = MutableStateFlow(emptyMap<Int, RemovedRows?>())

    /** The media of the held entries, now and each time that changes. */
    val mediaIds: Flow<Set<Int>> = held.map { it.keys }.distinctUntilChanged()

    operator fun contains(mediaId: Int): Boolean = mediaId in held.value

    /** Holds the entry back, with what was [removed] once that is known. */
    fun hold(mediaId: Int, removed: RemovedRows? = null) = held.update { it + (mediaId to (removed ?: it[mediaId])) }

    fun removed(mediaId: Int): RemovedRows? = held.value[mediaId]

    /** AniList has these [rows] now, so an undo brings them back, with the edits that waited on top. */
    fun found(rows: LibraryEntryRows) = held.update { held ->
        val mediaId = rows.entry.mediaId
        val removed = held[mediaId] ?: return@update held
        held + (mediaId to RemovedRows(removed.viewerId, rows.under(removed.edits) ?: removed.rows, removed.edits))
    }

    fun settle(mediaId: Int) = held.update { it - mediaId }

    fun settleAll() = held.update { emptyMap() }
}

/** An entry that the Viewer [viewerId] removed, as it was stored, with the [edits] that waited to be sent. */
internal class RemovedRows(val viewerId: Int, val rows: LibraryEntryRows, val edits: List<PendingEditEntity>)
