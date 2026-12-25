// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.testing

import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.feature.library.api.IncrementResult
import dev.vlamikx.anikanso.feature.library.api.LibraryEntryActions
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/** Records what was asked for, and changes nothing. */
class FakeLibraryEntryActions : LibraryEntryActions {

    override val undoable = MutableStateFlow(emptySet<Int>())

    /** What every +1 comes to. */
    var result: IncrementResult = IncrementResult.Progressed

    /** Whether a title can be added. False is when it already is in the Library. */
    var adds = true

    /** Called with each title that is added, which a test can put into a Library of its own. */
    var onAdd: (mediaId: Int, status: MediaListStatus) -> Unit = { _, _ -> }

    private val recorded = mutableListOf<Int>()
    private val recordedAdds = mutableListOf<Pair<Int, MediaListStatus>>()
    private val recordedUndoneAdds = mutableListOf<Int>()
    private val recordedRemovals = mutableListOf<Removal>()

    /** The media of every +1 so far, the oldest first. */
    val incremented: List<Int> get() = recorded.toList()

    /** The media added so far, each with its status, the oldest first. */
    val added: List<Pair<Int, MediaListStatus>> get() = recordedAdds.toList()

    /** The media whose add was undone so far, the oldest first. */
    val undoneAdds: List<Int> get() = recordedUndoneAdds.toList()

    /** What happened to removed entries so far, the oldest first. */
    val removals: List<Removal> get() = recordedRemovals.toList()

    override suspend fun incrementProgress(mediaId: Int): IncrementResult {
        recorded += mediaId
        return result
    }

    override suspend fun add(mediaId: Int, status: MediaListStatus): Boolean {
        recordedAdds += mediaId to status
        if (adds) onAdd(mediaId, status)
        return adds
    }

    override suspend fun undoAdd(mediaId: Int) {
        recordedUndoneAdds += mediaId
    }

    override suspend fun remove(mediaId: Int, undoable: Boolean) {
        recordedRemovals += Removal.Removed(mediaId, undoable)
        if (undoable) this.undoable.update { it + mediaId }
    }

    override suspend fun undoRemove(mediaId: Int) {
        recordedRemovals += Removal.Undone(mediaId)
        undoable.update { it - mediaId }
    }

    override fun settleRemove(mediaId: Int) {
        recordedRemovals += Removal.Settled(mediaId)
        undoable.update { it - mediaId }
    }

    /** One call about the removal of an entry. */
    sealed interface Removal {
        data class Removed(val mediaId: Int, val undoable: Boolean) : Removal

        data class Undone(val mediaId: Int) : Removal

        data class Settled(val mediaId: Int) : Removal
    }
}
