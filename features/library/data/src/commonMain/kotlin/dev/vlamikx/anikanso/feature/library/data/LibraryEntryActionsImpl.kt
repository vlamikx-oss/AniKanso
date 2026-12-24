// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.data

import androidx.room3.withWriteTransaction
import dev.vlamikx.anikanso.core.common.TimeZoneProvider
import dev.vlamikx.anikanso.core.database.AppDatabase
import dev.vlamikx.anikanso.core.database.toCard
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.airedEpisodes
import dev.vlamikx.anikanso.feature.library.api.IncrementResult
import dev.vlamikx.anikanso.feature.library.api.LibraryEntryActions
import dev.vlamikx.anikanso.feature.library.domain.EntryRules
import dev.vlamikx.anikanso.feature.library.domain.TrackedEntry
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.flow.first
import kotlin.time.Clock

/** The Library's rules on the stored entries. What is removed waits in [removals] while it can be undone. */
@ContributesBinding(AppScope::class)
@Inject
internal class LibraryEntryActionsImpl(
    private val database: AppDatabase,
    private val pendingEdits: PendingEditStore,
    private val edits: RuledEdits,
    private val removals: UndoableRemovals,
    clock: Clock,
    timeZone: TimeZoneProvider,
) : LibraryEntryActions {

    private val rules = EntryRules(clock, timeZone)

    override suspend fun incrementProgress(mediaId: Int): IncrementResult {
        val after = edits.edit(mediaId) { entry, media ->
            rules.plusOne(entry, media, media.airedEpisodes(newestAired = null))
        }
        return when (after?.status) {
            null -> IncrementResult.Unchanged
            MediaListStatus.COMPLETED -> IncrementResult.Completed(scored = after.scoreRaw > 0)
            else -> IncrementResult.Progressed
        }
    }

    override suspend fun add(mediaId: Int, status: MediaListStatus): Boolean {
        val added = database.withWriteTransaction {
            if (database.viewerDao().id() == null) return@withWriteTransaction false
            // Whoever adds an adult title has it in front of them.
            val card = database.catalogueDao().media(mediaId, showAdult = true).first()?.toCard()
                ?: return@withWriteTransaction false
            val entry = rules.pick(TrackedEntry.New, card, status).after
            pendingEdits.add(newEntry(mediaId, status).let { it.copy(entry = it.entry.with(entry)) }, card)
        }
        // The new entry takes the place of the one that could have come back.
        if (added) removals.settle(mediaId)
        return added
    }

    override suspend fun remove(mediaId: Int, undoable: Boolean) {
        if (!undoable) {
            pendingEdits.delete(mediaId)
            return
        }
        // Before the removal is stored, or a flush that runs already could send it.
        removals.hold(mediaId)
        try {
            pendingEdits.delete(mediaId)?.let { removals.hold(mediaId, it) }
        } finally {
            if (removals.removed(mediaId) == null) removals.settle(mediaId)
        }
    }

    override suspend fun undoRemove(mediaId: Int) {
        val removed = removals.removed(mediaId) ?: return
        try {
            pendingEdits.restore(removed)
        } finally {
            removals.settle(mediaId)
        }
    }

    override fun settleRemove(mediaId: Int) = removals.settle(mediaId)
}
