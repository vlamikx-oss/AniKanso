// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.auth.data

import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.common.Lane
import dev.vlamikx.anikanso.core.database.ViewerEntity
import dev.vlamikx.anikanso.feature.auth.api.ViewerOption
import dev.vlamikx.anikanso.feature.auth.domain.ViewerToken
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Deferred
import kotlin.time.Clock
import kotlin.time.Instant

/**
 * Stands in for AniList under the Feature: it answers each call with the next queued answer and records the call, at
 * the time of the test's [clock] (ADR-0078). A call with no answer left fails the test.
 */
internal class ScriptedViewerRemoteDataSource(private val clock: Clock) : ViewerRemoteDataSource {

    private val viewerAnswers = ArrayDeque<Result<ViewerEntity>>()
    private var beforeAnswer: (suspend () -> Unit)? = null
    private val updateAnswers = ArrayDeque<Deferred<Result<Int>>>()
    private val recorded = mutableListOf<Call>()

    /** Every call so far, the oldest first. */
    val calls: List<Call> get() = recorded.toList()

    /** Queues [answer] for the next call that has none yet. */
    fun enqueueViewer(answer: Result<ViewerEntity>) {
        viewerAnswers += answer
    }

    /** Queues [answer] for the next change that has none yet. */
    fun enqueueUpdate(answer: Result<Int>) {
        updateAnswers += CompletableDeferred(answer)
    }

    /** Queues an answer that the change waits for until the test completes it. */
    fun enqueueLateUpdate(): CompletableDeferred<Result<Int>> =
        CompletableDeferred<Result<Int>>().also { updateAnswers += it }

    /** Runs [action] while the next call for the Viewer is on its way, before it is answered. */
    fun duringNextViewer(action: suspend () -> Unit) {
        beforeAnswer = action
    }

    override suspend fun viewer(lane: Lane): Result<ViewerEntity> {
        val answer = answer(Call.Viewer(lane, clock.now()))
        beforeAnswer?.also { beforeAnswer = null }?.invoke()
        return answer
    }

    override suspend fun viewerOf(candidate: ViewerToken, lane: Lane): Result<ViewerEntity> =
        answer(Call.ViewerOf(candidate.value, lane, clock.now()))

    override suspend fun update(option: ViewerOption, lane: Lane): Result<Int> {
        recorded += Call.Update(option, lane, clock.now())
        return checkNotNull(updateAnswers.removeFirstOrNull()) {
            "No answer is queued for call ${recorded.size}."
        }.await()
    }

    private fun answer(call: Call): Result<ViewerEntity> {
        recorded += call
        return checkNotNull(viewerAnswers.removeFirstOrNull()) { "No answer is queued for call ${recorded.size}." }
    }

    /** One call: which method, with what, and when by the test clock. */
    sealed interface Call {
        data class Viewer(val lane: Lane, val at: Instant) : Call
        data class ViewerOf(val token: String, val lane: Lane, val at: Instant) : Call
        data class Update(val option: ViewerOption, val lane: Lane, val at: Instant) : Call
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
