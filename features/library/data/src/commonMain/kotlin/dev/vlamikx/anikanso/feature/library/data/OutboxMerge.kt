// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.data

import dev.vlamikx.anikanso.core.database.PendingEditEntity
import dev.vlamikx.anikanso.core.database.PendingField
import kotlin.time.Duration
import kotlin.time.Instant

/**
 * What becomes of a Pending edit's fields once AniList has said what it has (ADR-0066): the [sent] ones go there, and
 * the [lost] ones, here with the Viewer's values, were changed there later. AniList already has the others.
 */
internal class Merge(val sent: Set<PendingField>, val lost: Map<PendingField, String> = emptyMap())

/**
 * Compares each field with what [aniLists] has. One that is as it was when the edit began was changed here alone. One
 * with a third value is a Conflict, which the later change wins. AniList's clock is [clockOffset] ahead of the device's.
 */
internal fun OutgoingEdit.Change.mergeWith(aniLists: RemoteLibraryEntry, clockOffset: Duration): Merge {
    val there = EditableEntry(aniLists.entry, aniLists.customLists)
    val theirs = EntryFields.associate { it.key to it.read(there) }
    val (settled, open) = edits.partition { it.value == theirs[it.field] }
    val (sent, lost) = open.partition { edit ->
        theirs[edit.field] == edit.baseOrNoEntrys() || !aniLists.entry.updatedAt.isAfter(edit.editedAt + clockOffset)
    }
    val sentFields = sent.map { it.field }.toSet()
    // AniList adds one to the count when it gets the status, even if it has the count that the Viewer typed.
    val aniListCounts = PendingField.STATUS in sentFields && entry.finishesRewatchFrom(there.entry.status)
    val count = settled.map { it.field }.filter { aniListCounts && it == PendingField.REWATCHES }
    return Merge(sentFields + count, lost.associate { it.field to it.value })
}

/**
 * Whether AniList's entry was changed after the Viewer deleted it here. What this device itself sent just before may
 * have reached AniList after the deletion was made, and that isn't a change made elsewhere.
 */
internal fun OutgoingEdit.Deletion.losesTo(aniLists: RemoteLibraryEntry, clockOffset: Duration): Boolean {
    val changedAt = aniLists.entry.updatedAt
    return changedAt != knownUpdatedAt && changedAt.isAfter(editedAt + clockOffset)
}

/** A field that only says what every new entry has was nobody's choice. To a new entry it is as good as no entry. */
private fun PendingEditEntity.baseOrNoEntrys(): String? = base ?: newEntrysValue(field)

private fun Instant?.isAfter(edit: Instant): Boolean = this != null && this > edit
