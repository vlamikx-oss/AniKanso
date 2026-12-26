// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.data

import dev.vlamikx.anikanso.core.database.PendingEditEntity
import dev.vlamikx.anikanso.core.database.PendingField
import kotlin.time.Duration
import kotlin.time.Instant

/**
 * What becomes of a Pending edit's fields once AniList has said what it has (ADR-0066): the [sent] ones go there, and
 * the [lost] ones, here with the Viewer's values, stay as they are there. AniList already has the others. [unseen] is
 * whether the Viewer added what AniList turned out to have already ([addsOver]).
 */
internal class Merge(
    val sent: Set<PendingField>,
    val lost: Map<PendingField, String> = emptyMap(),
    val unseen: Boolean = false,
)

/**
 * Compares each field with what [aniLists] has. One that is as it was when the edit began was changed here alone. One
 * with a third value is a Conflict, which the later change wins, unless this device sent that value and got no answer.
 * AniList's clock is [clockOffset] ahead of the device's.
 *
 * An add over an entry that nobody here has seen loses every Conflict, however old that entry is.
 */
internal fun OutgoingEdit.Change.mergeWith(aniLists: RemoteLibraryEntry, clockOffset: Duration): Merge {
    val there = EditableEntry(aniLists.entry, aniLists.customLists)
    val theirs = EntryFields.associate { it.key to it.read(there) }
    val (settled, open) = edits.partition { it.value == theirs[it.field] }
    val unseen = addsOver(aniLists)
    val conflicts = open.filter { edit ->
        val value = theirs[edit.field]
        val isLater = !aniLists.entry.updatedAt.isAfter(edit.editedAt + clockOffset)
        value != edit.baseOrNoEntrys() &&
            unansweredTries.none { it[edit.field] == value } &&
            !(isLater && !(unseen && edit.isOfAnAdd))
    }
    // What a status fills in makes no sense under another one.
    val statusLost = unseen && conflicts.any { it.field == PendingField.STATUS && it.isOfAnAdd }
    val (lost, sent) = open.partition { it in conflicts || (statusLost && it.isOfAnAdd && it.field in FilledByAStatus) }
    val sentFields = sent.map { it.field }.toSet()
    // AniList adds one to the count when it gets the status, even if it has the count that the Viewer typed.
    val aniListCounts = PendingField.STATUS in sentFields && entry.finishesRewatchFrom(there.entry.status)
    val count = settled.map { it.field }.filter { aniListCounts && it == PendingField.REWATCHES }
    return Merge(sentFields + count, lost.associate { it.field to it.value }, unseen)
}

/**
 * Whether the Viewer added this entry without knowing of the one that AniList has, [aniLists]. It isn't so when that one
 * came from this device, which only got no answer.
 */
private fun OutgoingEdit.Change.addsOver(aniLists: RemoteLibraryEntry): Boolean =
    edits.any { it.isOfAnAdd } && !isOurSave(aniLists)

/**
 * Whether AniList's entry was changed after the Viewer deleted it here, or was never seen here. What this device itself
 * sent just before may have reached AniList after the deletion was made, and that isn't a change made elsewhere.
 */
internal fun OutgoingEdit.Deletion.losesTo(aniLists: RemoteLibraryEntry, clockOffset: Duration): Boolean {
    val there = EditableEntry(aniLists.entry, aniLists.customLists)
    val isOurs = if (entryId == null) unansweredTries.any(there::isJust) else isOurSave(aniLists)
    if (isOurs) return false
    val changedAt = aniLists.entry.updatedAt
    // Without an id, the Viewer removed only what they had added here, and never saw this one.
    return entryId == null || (changedAt != knownUpdatedAt && changedAt.isAfter(editedAt + clockOffset))
}

/** Whether AniList has just what this device sent without getting an answer. */
private fun OutgoingEdit.isOurSave(aniLists: RemoteLibraryEntry): Boolean {
    val there = EditableEntry(aniLists.entry, aniLists.customLists)
    return unansweredTries.any { sent -> EntryFields.all { it.key !in sent || it.read(there) == sent[it.key] } }
}

/**
 * Whether this entry, as AniList has it, is what an add of the [sent] fields makes, and no more. One with anything else
 * may be another device's. AniList lists the sections of a score with 0 when nobody has given one.
 */
internal fun EditableEntry.isJust(sent: Map<PendingField, String>): Boolean {
    val plain = copy(entry = entry.copy(advancedScores = entry.advancedScores.filterValues { it != 0.0 }))
    return EntryFields.all { it.read(plain) == (sent[it.key] ?: newEntrysValue(it.key)) }
}

/**
 * Whether this is part of adding an entry: it has no base, because the device knew of no entry then. That stays so when a
 * Sync finds one before the edit is sent.
 */
internal val PendingEditEntity.isOfAnAdd: Boolean get() = base == null

/** The fields that a pick of a status can fill in. */
private val FilledByAStatus = setOf(
    PendingField.PROGRESS,
    PendingField.PROGRESS_VOLUMES,
    PendingField.REWATCHES,
    PendingField.STARTED_ON,
    PendingField.COMPLETED_ON,
)

/** A field that only says what every new entry has was nobody's choice. To a new entry it is as good as no entry. */
private fun PendingEditEntity.baseOrNoEntrys(): String? = base ?: newEntrysValue(field)

private fun Instant?.isAfter(edit: Instant): Boolean = this != null && this > edit
