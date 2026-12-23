// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.discover.data

import dev.vlamikx.anikanso.core.common.Lane
import dev.vlamikx.anikanso.core.database.CataloguePage
import dev.vlamikx.anikanso.feature.discover.domain.Chart
import kotlin.time.Clock
import kotlin.time.Instant

/**
 * Stands in for AniList under the repository: it answers each call with the next queued answer and records the call,
 * at the time of the test's [clock] (ADR-0078). A call with no answer left fails the test. Give each method you add its
 * own queue and its own [Call].
 */
internal class ScriptedDiscoverRemoteDataSource(private val clock: Clock) : DiscoverRemoteDataSource {

    private val chartAnswers = ArrayDeque<Result<CataloguePage>>()
    private val recorded = mutableListOf<Call>()

    /** Every call so far, the oldest first. */
    val calls: List<Call> get() = recorded.toList()

    /** Queues [answer] for the next call of [chart] that has none yet. */
    fun enqueueChart(answer: Result<CataloguePage>) {
        chartAnswers += answer
    }

    override suspend fun chart(chart: Chart, page: Int, showAdult: Boolean, lane: Lane): Result<CataloguePage> {
        recorded += Call.ChartPage(chart, page, showAdult, lane, clock.now())
        return checkNotNull(chartAnswers.removeFirstOrNull()) { "No answer is queued for call ${recorded.size}." }
    }

    /** One call: which method, with what, and when by the test clock. */
    sealed interface Call {
        data class ChartPage(
            val chart: Chart,
            val page: Int,
            val showAdult: Boolean,
            val lane: Lane,
            val at: Instant,
        ) : Call
    }
}
