// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.data

import com.apollographql.apollo.ApolloClient
import com.apollographql.apollo.api.Optional
import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.common.Lane
import dev.vlamikx.anikanso.core.database.AiringScheduleEntity
import dev.vlamikx.anikanso.core.database.LibraryEntryEntity
import dev.vlamikx.anikanso.core.database.PendingField
import dev.vlamikx.anikanso.core.model.MediaCard
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.network.asViewer
import dev.vlamikx.anikanso.core.network.executeForData
import dev.vlamikx.anikanso.core.network.graphql.type.FuzzyDateInput
import dev.vlamikx.anikanso.core.network.inLane
import dev.vlamikx.anikanso.core.network.toMediaCard
import dev.vlamikx.anikanso.feature.library.data.graphql.AiringEpisodesQuery
import dev.vlamikx.anikanso.feature.library.data.graphql.DeleteLibraryEntryMutation
import dev.vlamikx.anikanso.feature.library.data.graphql.LibraryChunkQuery
import dev.vlamikx.anikanso.feature.library.data.graphql.LibraryEntriesOfQuery
import dev.vlamikx.anikanso.feature.library.data.graphql.LibraryMediaQuery
import dev.vlamikx.anikanso.feature.library.data.graphql.LibraryPageQuery
import dev.vlamikx.anikanso.feature.library.data.graphql.SaveLibraryEntryMutation
import dev.vlamikx.anikanso.feature.library.data.graphql.fragment.LibraryEntryFields
import dev.zacsweers.metro.Inject
import kotlin.math.roundToInt
import kotlin.time.Instant
import dev.vlamikx.anikanso.core.network.graphql.type.MediaListStatus as RemoteListStatus
import dev.vlamikx.anikanso.core.network.graphql.type.MediaType as RemoteMediaType

/** Asks AniList, with the operations in `src/commonMain/graphql`. */
@Inject
internal class ApolloLibraryRemoteDataSource(private val client: ApolloClient) : LibraryRemoteDataSource {

    override suspend fun chunk(viewerId: Int, type: MediaType, chunk: Int, lane: Lane): Result<LibraryChunk> =
        client.query(LibraryChunkQuery(viewerId, type.toRemote(), chunk)).inLane(lane).asViewer().executeForData()
            .mapPresent { data ->
                val collection = data.MediaListCollection
                collection?.lists?.let { lists ->
                    LibraryChunk(
                        entries = lists.flatMap { it?.entries.orEmpty() }
                            .mapNotNull { it?.libraryEntryFields?.toLibraryEntry() },
                        hasNext = collection.hasNextChunk ?: false,
                    )
                }
            }

    override suspend fun entriesOf(viewerId: Int, mediaIds: List<Int>, lane: Lane): Result<FoundEntries> = client.query(
        LibraryEntriesOfQuery(viewerId, mediaIds),
    ).inLane(lane).asViewer().executeForData().mapPresent { data ->
        // An entry AniList couldn't give isn't one it doesn't have, and nothing says which it is.
        data.Page?.mediaList?.takeIf { null !in it }?.mapNotNull { it?.libraryEntryFields }?.let { found ->
            FoundEntries(
                entries = found.mapNotNull { it.toLibraryEntry() },
                mediaIds = found.map { it.mediaId }.toSet(),
            )
        }
    }

    override suspend fun page(viewerId: Int, page: Int, lane: Lane): Result<LibraryPage> =
        client.query(LibraryPageQuery(viewerId, page)).inLane(lane).asViewer().executeForData().mapPresent { data ->
            val hasNext = data.Page?.pageInfo?.hasNextPage
            // One that AniList couldn't give is a change that the walk would pass without storing it.
            val entries = data.Page?.mediaList?.takeIf { null !in it }
            if (hasNext == null || entries == null) {
                null
            } else {
                LibraryPage(entries.mapNotNull { it?.libraryEntryFields?.toLibraryEntry() }, hasNext)
            }
        }

    /** Not as the Viewer: a Guest gets the same, and so does a Viewer whose Session lapsed. */
    override suspend fun media(mediaId: Int, lane: Lane): Result<MediaCard> =
        client.query(LibraryMediaQuery(mediaId)).inLane(lane).executeForData()
            .mapPresent { it.Media?.mediaCardFields?.toMediaCard() }

    /** Not as the Viewer: a Guest gets the same, adult anime too. */
    override suspend fun airing(
        mediaIds: List<Int>,
        from: Instant,
        until: Instant,
        page: Int,
        lane: Lane,
    ): Result<AiringPage> = client.query(
        // AniList leaves out both ends.
        AiringEpisodesQuery(mediaIds, after = from.toSeconds() - 1, before = until.toSeconds(), page),
    ).inLane(lane).executeForData().mapPresent { data ->
        val hasNext = data.Page?.pageInfo?.hasNextPage
        // What the answer lacks is deleted here, so one that AniList couldn't give must not pass for one that is off.
        val episodes = data.Page?.airingSchedules?.takeIf { null !in it }
        if (hasNext == null || episodes == null) {
            null
        } else {
            AiringPage(
                episodes.filterNotNull().map {
                    AiringScheduleEntity(it.mediaId, it.episode, Instant.fromEpochSeconds(it.airingAt.toLong()))
                },
                hasNext,
            )
        }
    }

    override suspend fun save(edit: EntrySave, lane: Lane): Result<RemoteLibraryEntry> =
        client.mutation(edit.toMutation()).inLane(lane).asViewer().executeForData()
            .mapPresent { it.SaveMediaListEntry?.libraryEntryFields?.toLibraryEntry() }

    override suspend fun delete(entryId: Int, lane: Lane): Result<Unit> =
        client.mutation(DeleteLibraryEntryMutation(entryId)).inLane(lane).asViewer().executeForData()
            .mapPresent { data -> Unit.takeIf { data.DeleteMediaListEntry?.deleted == true } }
}

/** Fails when [transform] finds what was asked for missing: the caller would take it for an empty Library. */
private inline fun <T, R : Any> Result<T>.mapPresent(transform: (T) -> R?): Result<R> = fold(
    onSuccess = { data -> transform(data)?.let { Result.success(it) } ?: Result.failure(AppError.Unknown()) },
    onFailure = { Result.failure(it) },
)

private fun MediaType.toRemote(): RemoteMediaType = when (this) {
    MediaType.ANIME -> RemoteMediaType.ANIME
    MediaType.MANGA -> RemoteMediaType.MANGA
}

/** Leaves out every field that isn't one of the edit's, which AniList then leaves as it is. */
private fun EntrySave.toMutation(): SaveLibraryEntryMutation {
    fun <T> sent(field: PendingField, value: LibraryEntryEntity.() -> T): Optional<T> =
        if (field in fields) Optional.present(entry.entry.value()) else Optional.absent()
    return SaveLibraryEntryMutation(
        id = Optional.presentIfNotNull(entryId),
        mediaId = if (entryId == null) Optional.present(entry.entry.mediaId) else Optional.absent(),
        status = sent(PendingField.STATUS) { RemoteListStatus.safeValueOf(status.name) },
        scoreRaw = sent(PendingField.SCORE_RAW) { scoreRaw },
        progress = sent(PendingField.PROGRESS) { progress },
        progressVolumes = sent(PendingField.PROGRESS_VOLUMES) { progressVolumes },
        repeat = sent(PendingField.REWATCHES) { rewatches },
        `private` = sent(PendingField.PRIVATE) { private },
        // Only a date is documented to be cleared with a null.
        notes = sent(PendingField.NOTES) { notes.orEmpty() },
        hiddenFromStatusLists = sent(PendingField.HIDDEN_FROM_STATUS_LISTS) { hiddenFromStatusLists },
        customLists = sent(PendingField.CUSTOM_LISTS) { entry.customLists.sorted() },
        // By their place alone: AniList knows the sections in this order.
        advancedScores = sent(PendingField.ADVANCED_SCORES) { advancedScores.values.toList() },
        startedAt = sent(PendingField.STARTED_ON) { fuzzyDate(startedYear, startedMonth, startedDay) },
        completedAt = sent(PendingField.COMPLETED_ON) { fuzzyDate(completedYear, completedMonth, completedDay) },
    )
}

/** Null, which clears it, when no part of the date is known. */
private fun fuzzyDate(year: Int?, month: Int?, day: Int?): FuzzyDateInput? =
    if (year == null && month == null && day == null) {
        null
    } else {
        FuzzyDateInput(Optional.present(year), Optional.present(month), Optional.present(day))
    }

/** Null when the app has no place for it: its status is a new one, or it has no media that the app can show. */
private fun LibraryEntryFields.toLibraryEntry(): RemoteLibraryEntry? {
    val card = media?.mediaCardFields?.toMediaCard() ?: return null
    val knownStatus = MediaListStatus.entries.find { it.name == status?.name } ?: return null
    return RemoteLibraryEntry(
        entry = LibraryEntryEntity(
            mediaId = mediaId,
            entryId = id,
            status = knownStatus,
            scoreRaw = score?.roundToInt() ?: 0,
            progress = progress ?: 0,
            progressVolumes = progressVolumes ?: 0,
            rewatches = repeat ?: 0,
            priority = priority ?: 0,
            private = `private` ?: false,
            // They are cleared with an empty text. The app has null for that, to compare the two.
            notes = notes?.ifEmpty { null },
            hiddenFromStatusLists = hiddenFromStatusLists ?: false,
            advancedScores = advancedScores.jsonEntries<Number>().mapValues { (_, score) -> score.toDouble() },
            startedYear = startedAt?.year,
            startedMonth = startedAt?.month,
            startedDay = startedAt?.day,
            completedYear = completedAt?.year,
            completedMonth = completedAt?.month,
            completedDay = completedAt?.day,
            createdAt = createdAt.toInstant(),
            updatedAt = updatedAt.toInstant(),
        ),
        media = card,
        synonyms = media.synonyms.orEmpty().filterNotNull(),
        customLists = customLists.jsonEntries<Boolean>().filterValues { it }.keys,
    )
}

/**
 * The entries of this JSON object whose value is a [V], in AniList's order. AniList sends null, or an empty array, when
 * the Viewer has none.
 */
private inline fun <reified V> Any?.jsonEntries(): Map<String, V> = buildMap {
    for ((name, value) in (this@jsonEntries as? Map<*, *>).orEmpty()) if (name is String && value is V) put(name, value)
}

/** AniList counts seconds, and 0 is a time it doesn't know. */
private fun Int?.toInstant(): Instant? = this?.takeIf { it > 0 }?.let { Instant.fromEpochSeconds(it.toLong()) }

/** AniList counts in whole seconds, which fit until 2038. */
private fun Instant.toSeconds(): Int = epochSeconds.toInt()
