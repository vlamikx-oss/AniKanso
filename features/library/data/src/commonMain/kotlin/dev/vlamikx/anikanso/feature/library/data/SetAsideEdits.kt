// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.data

import androidx.room3.withWriteTransaction
import dev.vlamikx.anikanso.core.database.AppDatabase
import dev.vlamikx.anikanso.core.database.PendingEditEntity
import dev.vlamikx.anikanso.core.database.PendingField
import dev.vlamikx.anikanso.core.model.MediaCard
import dev.vlamikx.anikanso.feature.library.api.SetAside
import dev.zacsweers.metro.Inject
import kotlin.time.Clock

/** What the Outbox dropped of the Viewer [viewerId]'s edits. */
internal sealed interface SetAsideEdit : SetAside {
    val viewerId: Int
}

/** The [values] that lost a Conflict, by media and field, as JSON. */
internal data class LostValues(override val viewerId: Int, val values: Map<Int, Map<PendingField, String>>) :
    SetAsideEdit

/** An entry as the Viewer had it here when it was found to be gone on AniList. */
internal data class RemovedEntry(override val viewerId: Int, val entry: EditableEntry, val media: MediaCard) :
    SetAsideEdit

/** The deletion of the entry of the media [mediaId]. */
internal data class LostDeletion(override val viewerId: Int, val mediaId: Int) : SetAsideEdit

/** Makes new edits of the ones that were set aside. They start from what AniList has, so they win the next time. */
@Inject
internal class SetAsideEdits(
    private val database: AppDatabase,
    private val pendingEdits: PendingEditStore,
    private val clock: Clock,
) {
    private val dao = database.libraryEditWriteDao()

    suspend fun bringBack(what: SetAside) {
        database.withWriteTransaction {
            if (what is SetAsideEdit && database.viewerDao().id() == what.viewerId) bringBack(what)
        }
    }

    private suspend fun bringBack(what: SetAsideEdit) {
        when (what) {
            is LostValues -> what.values.forEach { (mediaId, values) -> useAgain(mediaId, values) }
            is RemovedEntry -> pendingEdits.add(what.entry, what.media)
            is LostDeletion -> pendingEdits.delete(what.mediaId)
        }
    }

    /** A field that the Viewer has edited again since then stays as it is: that is what they want now. */
    private suspend fun useAgain(mediaId: Int, values: Map<PendingField, String>) {
        val stored = dao.entry(mediaId) ?: return
        val editedSince = dao.pending(mediaId).map { it.field }.toSet()
        val edits = (values - editedSince).map { (field, value) ->
            PendingEditEntity(mediaId, field, base = null, value, clock.now())
        }
        val current = EditableEntry(stored.entry, dao.customLists(mediaId).toSet())
        pendingEdits.save(current.withEdits(edits))
    }
}
