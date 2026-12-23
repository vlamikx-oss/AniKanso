// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.data

import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.common.Lane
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
    private val recorded = mutableListOf<Call>()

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

    /** Forgets the answers that no call took. */
    fun dropAnswers() {
        chunkAnswers.clear()
        entriesOfAnswers.clear()
        pageAnswers.clear()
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

    /** One call: which method, with what, and when by the test clock. */
    sealed interface Call {
        data class Chunk(val viewerId: Int, val type: MediaType, val chunk: Int, val lane: Lane, val at: Instant) : Call

        data class EntriesOf(val viewerId: Int, val mediaIds: List<Int>, val lane: Lane, val at: Instant) : Call

        data class Page(val viewerId: Int, val page: Int, val lane: Lane, val at: Instant) : Call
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
