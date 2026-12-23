// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.auth.data

import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.common.Lane
import dev.vlamikx.anikanso.core.database.ViewerEntity
import dev.vlamikx.anikanso.feature.auth.domain.ViewerToken
import kotlin.time.Clock
import kotlin.time.Instant

/**
 * Stands in for AniList under the Feature: it answers each call with the next queued answer and records the call, at
 * the time of the test's [clock] (ADR-0078). A call with no answer left fails the test.
 */
internal class ScriptedViewerRemoteDataSource(private val clock: Clock) : ViewerRemoteDataSource {

    private val viewerAnswers = ArrayDeque<Result<ViewerEntity>>()
    private val recorded = mutableListOf<Call>()

    /** Every call so far, the oldest first. */
    val calls: List<Call> get() = recorded.toList()

    /** Queues [answer] for the next call that has none yet. */
    fun enqueueViewer(answer: Result<ViewerEntity>) {
        viewerAnswers += answer
    }

    override suspend fun viewer(lane: Lane): Result<ViewerEntity> = answer(Call.Viewer(lane, clock.now()))

    override suspend fun viewerOf(candidate: ViewerToken, lane: Lane): Result<ViewerEntity> =
        answer(Call.ViewerOf(candidate.value, lane, clock.now()))

    private fun answer(call: Call): Result<ViewerEntity> {
        recorded += call
        return checkNotNull(viewerAnswers.removeFirstOrNull()) { "No answer is queued for call ${recorded.size}." }
    }

    /** One call: which method, with what, and when by the test clock. */
    sealed interface Call {
        data class Viewer(val lane: Lane, val at: Instant) : Call
        data class ViewerOf(val token: String, val lane: Lane, val at: Instant) : Call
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
