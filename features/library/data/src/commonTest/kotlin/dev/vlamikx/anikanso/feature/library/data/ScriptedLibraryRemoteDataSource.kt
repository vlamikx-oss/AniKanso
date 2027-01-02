// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.data

import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.common.Lane
import dev.vlamikx.anikanso.core.database.PendingField
import dev.vlamikx.anikanso.core.model.MediaCard
import dev.vlamikx.anikanso.core.model.MediaType
import kotlinx.coroutines.delay
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Instant

/**
 * Stands in for AniList under the Feature: it answers each call with the next queued answer and records the call, at
 * the time of the test's [clock] (ADR-0078). A call with no answer left fails the test.
 */
internal class ScriptedLibraryRemoteDataSource(private val clock: Clock) : LibraryRemoteDataSource {

    private val chunkAnswers = ArrayDeque<Result<LibraryChunk>>()
    private val entriesOfAnswers = ArrayDeque<Result<FoundEntries>>()
    private val pageAnswers = ArrayDeque<Result<LibraryPage>>()
    private val airingAnswers = ArrayDeque<Result<AiringPage>>()
    private val saveAnswers = ArrayDeque<Result<RemoteLibraryEntry>>()
    private val deleteAnswers = ArrayDeque<Result<Unit>>()
    private val mediaAnswers = ArrayDeque<Result<MediaCard>>()
    private val recorded = mutableListOf<Call>()

    /** The clock that AniList's times are from. */
    val serverClock = FakeServerClock()

    /** How long every answer takes. */
    var answersAfter: Duration = Duration.ZERO

    /** Every call so far, the oldest first. */
    val calls: List<Call> get() = recorded.toList()

    /** Queues [answer] for the next call of [chunk] that has none yet. */
    fun enqueueChunk(answer: Result<LibraryChunk>) {
        chunkAnswers += answer
    }

    /** Queues [answer] for the next call of [entriesOf] that has none yet. */
    fun enqueueEntriesOf(answer: Result<FoundEntries>) {
        entriesOfAnswers += answer
    }

    /** Queues [answer] for the next call of [page] that has none yet. */
    fun enqueuePage(answer: Result<LibraryPage>) {
        pageAnswers += answer
    }

    /** Queues [answer] for the next call of [airing] that has none yet. */
    fun enqueueAiring(answer: Result<AiringPage>) {
        airingAnswers += answer
    }

    /** Queues [answer] for the next call of [save] that has none yet. */
    fun enqueueSave(answer: Result<RemoteLibraryEntry>) {
        saveAnswers += answer
    }

    /** Queues [answer] for the next call of [delete] that has none yet. */
    fun enqueueDelete(answer: Result<Unit>) {
        deleteAnswers += answer
    }

    /** Queues [answer] for the next call of [media] that has none yet. */
    fun enqueueMedia(answer: Result<MediaCard>) {
        mediaAnswers += answer
    }

    /** Forgets the answers that no call took. */
    fun dropAnswers() {
        chunkAnswers.clear()
        entriesOfAnswers.clear()
        pageAnswers.clear()
        airingAnswers.clear()
        saveAnswers.clear()
        deleteAnswers.clear()
        mediaAnswers.clear()
    }

    override suspend fun chunk(viewerId: Int, type: MediaType, chunk: Int, lane: Lane): Result<LibraryChunk> {
        recorded += Call.Chunk(viewerId, type, chunk, lane, clock.now())
        delay(answersAfter)
        return checkNotNull(chunkAnswers.removeFirstOrNull()) { "No answer is queued for call ${recorded.size}." }
    }

    override suspend fun entriesOf(viewerId: Int, mediaIds: List<Int>, lane: Lane): Result<FoundEntries> {
        recorded += Call.EntriesOf(viewerId, mediaIds, lane, clock.now())
        delay(answersAfter)
        return checkNotNull(entriesOfAnswers.removeFirstOrNull()) { "No answer is queued for call ${recorded.size}." }
    }

    override suspend fun page(viewerId: Int, page: Int, lane: Lane): Result<LibraryPage> {
        recorded += Call.Page(viewerId, page, lane, clock.now())
        delay(answersAfter)
        return checkNotNull(pageAnswers.removeFirstOrNull()) { "No answer is queued for call ${recorded.size}." }
    }

    override suspend fun media(mediaId: Int, lane: Lane): Result<MediaCard> {
        recorded += Call.Media(mediaId, lane, clock.now())
        delay(answersAfter)
        return checkNotNull(mediaAnswers.removeFirstOrNull()) { "No answer is queued for call ${recorded.size}." }
    }

    override suspend fun airing(
        mediaIds: List<Int>,
        from: Instant,
        until: Instant,
        page: Int,
        lane: Lane,
    ): Result<AiringPage> {
        recorded += Call.Airing(mediaIds, from, until, page, lane, clock.now())
        delay(answersAfter)
        return checkNotNull(airingAnswers.removeFirstOrNull()) { "No answer is queued for call ${recorded.size}." }
    }

    override suspend fun save(edit: EntrySave, lane: Lane): Result<RemoteLibraryEntry> {
        val values = EntryFields.filter { it.key in edit.fields }.associate { it.key to it.read(edit.entry) }
        recorded += Call.Save(edit.entryId, edit.entry.entry.mediaId, values, lane, clock.now())
        delay(answersAfter)
        return checkNotNull(saveAnswers.removeFirstOrNull()) { "No answer is queued for call ${recorded.size}." }
    }

    override suspend fun delete(entryId: Int, lane: Lane): Result<Unit> {
        recorded += Call.Delete(entryId, lane, clock.now())
        delay(answersAfter)
        return checkNotNull(deleteAnswers.removeFirstOrNull()) { "No answer is queued for call ${recorded.size}." }
    }

    /** One call: which method, with what, and when by the test clock. */
    sealed interface Call {
        data class Chunk(val viewerId: Int, val type: MediaType, val chunk: Int, val lane: Lane, val at: Instant) : Call

        data class EntriesOf(val viewerId: Int, val mediaIds: List<Int>, val lane: Lane, val at: Instant) : Call

        data class Page(val viewerId: Int, val page: Int, val lane: Lane, val at: Instant) : Call

        data class Airing(
            val mediaIds: List<Int>,
            val from: Instant,
            val until: Instant,
            val page: Int,
            val lane: Lane,
            val at: Instant,
        ) : Call

        /** [fields] is what is sent of the entry, as JSON. */
        data class Save(
            val entryId: Int?,
            val mediaId: Int,
            val fields: Map<PendingField, String>,
            val lane: Lane,
            val at: Instant,
        ) : Call

        data class Delete(val entryId: Int, val lane: Lane, val at: Instant) : Call

        data class Media(val mediaId: Int, val lane: Lane, val at: Instant) : Call
    }

    companion object {
        /** AniList no longer accepts the Viewer's token. */
        val RefusedToken = AppError.TokenRefused()

        /** What was asked for by its id is gone. */
        val EntryDeletedElsewhere = AppError.Validation.InvalidId()

        /** AniList finds something wrong with the request, and would again. */
        val RejectedEdit = AppError.Validation.Other(listOf("The score format is invalid."))
    }
}
