// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.data

import dev.vlamikx.anikanso.core.database.LibraryEntryEntity
import dev.vlamikx.anikanso.core.database.PendingEditEntity
import dev.vlamikx.anikanso.core.database.PendingField
import dev.vlamikx.anikanso.core.model.MediaListStatus
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.nullable
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import kotlin.time.Instant

/** A Library entry with the names of the Custom lists it is in: all that an edit can change. */
internal data class EditableEntry(val entry: LibraryEntryEntity, val customLists: Set<String>)

/** One field that an edit can change, and how a Pending edit stores it as JSON. The same value is always the same JSON. */
internal class EntryField<T>(
    val key: PendingField,
    private val serializer: KSerializer<T>,
    private val get: EditableEntry.() -> T,
    private val set: EditableEntry.(T) -> EditableEntry,
) {
    fun read(entry: EditableEntry): String = Json.encodeToString(serializer, entry.get())

    fun write(entry: EditableEntry, json: String): EditableEntry = entry.set(Json.decodeFromString(serializer, json))
}

/** Every field that an edit can change. AniList's `priority` isn't one. */
internal val EntryFields: List<EntryField<*>> = listOf(
    entryField(
        PendingField.STATUS,
        String.serializer(),
        { status.name },
        { copy(status = MediaListStatus.valueOf(it)) },
    ),
    entryField(PendingField.SCORE_RAW, Int.serializer(), { scoreRaw }, { copy(scoreRaw = it) }),
    entryField(PendingField.PROGRESS, Int.serializer(), { progress }, { copy(progress = it) }),
    entryField(PendingField.PROGRESS_VOLUMES, Int.serializer(), { progressVolumes }, { copy(progressVolumes = it) }),
    entryField(PendingField.REWATCHES, Int.serializer(), { rewatches }, { copy(rewatches = it) }),
    entryField(PendingField.PRIVATE, Boolean.serializer(), { private }, { copy(private = it) }),
    entryField(PendingField.NOTES, String.serializer().nullable, { notes }, { copy(notes = it) }),
    entryField(
        PendingField.HIDDEN_FROM_STATUS_LISTS,
        Boolean.serializer(),
        { hiddenFromStatusLists },
        { copy(hiddenFromStatusLists = it) },
    ),
    EntryField(
        PendingField.CUSTOM_LISTS,
        ListSerializer(String.serializer()),
        { customLists.sorted() },
        { copy(customLists = it.toSet()) },
    ),
    entryField(
        PendingField.ADVANCED_SCORES,
        MapSerializer(String.serializer(), Double.serializer()),
        { advancedScores },
        { copy(advancedScores = it) },
    ),
    entryField(
        PendingField.STARTED_ON,
        StoredDate.serializer().nullable,
        { storedDate(startedYear, startedMonth, startedDay) },
        { copy(startedYear = it?.year, startedMonth = it?.month, startedDay = it?.day) },
    ),
    entryField(
        PendingField.COMPLETED_ON,
        StoredDate.serializer().nullable,
        { storedDate(completedYear, completedMonth, completedDay) },
        { copy(completedYear = it?.year, completedMonth = it?.month, completedDay = it?.day) },
    ),
)

/** A field that is a column of `library_entry`. */
private fun <T> entryField(
    key: PendingField,
    serializer: KSerializer<T>,
    get: LibraryEntryEntity.() -> T,
    set: LibraryEntryEntity.(T) -> LibraryEntryEntity,
) = EntryField(key, serializer, { entry.get() }, { copy(entry = entry.set(it)) })

/** A day of which any part may be unknown. */
@Serializable
private data class StoredDate(val year: Int?, val month: Int?, val day: Int?)

private fun storedDate(year: Int?, month: Int?, day: Int?): StoredDate? =
    if (year == null && month == null && day == null) null else StoredDate(year, month, day)

/** An entry as AniList had it before the Viewer deleted it here, by each field's JSON. */
@Serializable
internal data class DeletedEntry(
    val entryId: Int?,
    val priority: Int,
    val createdAt: Instant?,
    val updatedAt: Instant?,
    val fields: Map<PendingField, String>,
) {
    fun toJson(): String = Json.encodeToString(serializer(), this)

    companion object {
        fun of(aniLists: EditableEntry) = DeletedEntry(
            entryId = aniLists.entry.entryId,
            priority = aniLists.entry.priority,
            createdAt = aniLists.entry.createdAt,
            updatedAt = aniLists.entry.updatedAt,
            fields = EntryFields.associate { it.key to it.read(aniLists) },
        )

        fun fromJson(json: String): DeletedEntry = Json.decodeFromString(serializer(), json)
    }
}

/**
 * This entry, as AniList has it, with the [edits] of its Pending edit on top. AniList counts a finished Rewatch by
 * itself once the edit gets there, so nothing about it is pending, and this counts it meanwhile.
 */
internal fun EditableEntry.withEdits(edits: List<PendingEditEntity>): EditableEntry {
    val edited = replace(edits) { it.value }
    val finishesRewatch = edited.finishesRewatchFrom(entry.status)
    return if (finishesRewatch && edits.none { it.field == PendingField.REWATCHES }) edited.rewatched(1) else edited
}

/** This entry without the [edits] of its Pending edit, as AniList had it. The opposite of [withEdits]. */
internal fun EditableEntry.withoutEdits(edits: List<PendingEditEntity>): EditableEntry {
    val before = replace(edits) { it.base }
    val finishedRewatch = finishesRewatchFrom(before.entry.status)
    return if (finishedRewatch && edits.none { it.field == PendingField.REWATCHES }) before.rewatched(-1) else before
}

/** Whether this entry, which had the status [before], has just been watched or read to its end again. */
internal fun EditableEntry.finishesRewatchFrom(before: MediaListStatus): Boolean =
    before == MediaListStatus.REPEATING && entry.status == MediaListStatus.COMPLETED

private fun EditableEntry.rewatched(times: Int) = copy(entry = entry.copy(rewatches = entry.rewatches + times))

/** Takes the JSON that [value] picks of each edit. Where that is null, the field stays. */
private fun EditableEntry.replace(edits: List<PendingEditEntity>, value: (PendingEditEntity) -> String?) =
    edits.fold(this) { entry, edit ->
        val json = value(edit)
        val field = EntryFields.firstOrNull { it.key == edit.field }
        if (json == null || field == null) entry else field.write(entry, json)
    }
