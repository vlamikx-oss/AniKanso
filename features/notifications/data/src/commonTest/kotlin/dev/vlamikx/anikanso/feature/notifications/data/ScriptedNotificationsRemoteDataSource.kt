// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.notifications.data

import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.common.Lane
import kotlin.time.Clock
import kotlin.time.Instant

/**
 * Stands in for AniList under the Feature: it answers each call with the next queued answer and records the call, at
 * the time of the test's [clock] (ADR-0078). A call with no answer left fails the test.
 */
internal class ScriptedNotificationsRemoteDataSource(private val clock: Clock) : NotificationsRemoteDataSource {

    private val answers = ArrayDeque<suspend () -> Result<InboxPage>>()
    private val recorded = mutableListOf<Call>()

    /** Every call so far, the oldest first. */
    val calls: List<Call> get() = recorded.toList()

    /** Queues [answer] for the next call of [inbox] that has none yet. */
    fun enqueue(answer: Result<InboxPage>) = enqueue { answer }

    /** Queues an answer that takes its time, or during which something else happens. */
    fun enqueue(answer: suspend () -> Result<InboxPage>) {
        answers += answer
    }

    override suspend fun inbox(page: Int, lane: Lane): Result<InboxPage> {
        recorded += Call(page, lane, clock.now())
        return checkNotNull(answers.removeFirstOrNull()) { "No answer is queued for call ${recorded.size}." }()
    }

    /** One call: for which page, in which lane, and when by the test clock. */
    data class Call(val page: Int, val lane: Lane, val at: Instant)

    companion object {
        /** AniList no longer accepts the Viewer's token. */
        val RefusedToken = AppError.TokenRefused()
    }
}
