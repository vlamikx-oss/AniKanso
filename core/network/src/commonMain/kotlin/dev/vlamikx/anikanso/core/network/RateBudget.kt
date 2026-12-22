// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.network

import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

/**
 * How many requests may still go to AniList now (ADR-0073). It believes the smaller of two counts: the app's own sends
 * in the last minute, and what AniList last said is left, which also tells of other clients on the same budget.
 *
 * It isn't safe to call from several threads at once. Pass the same clock's time to every function.
 */
internal class RateBudget {

    private var limit = INITIAL_LIMIT

    /** When each request of the last minute was sent, the oldest first. */
    private val sends = ArrayDeque<Instant>()

    private var reported: Reported? = null

    /** How many requests may go at [now]. Zero or less means none. */
    fun left(now: Instant): Int {
        forgetOld(now)
        val byOwnSends = limit - sends.size
        return reported?.let { minOf(byOwnSends, it.remaining - it.sendsSince) } ?: byOwnSends
    }

    /** Whether more than a third of the limit is left at [now]. Below that, the rest is kept for screens. */
    fun isAboveReserve(now: Instant): Boolean = left(now) * RESERVE_DIVISOR > limit

    /** Counts a request that is sent at [now]. */
    fun spend(now: Instant) {
        sends += now
        reported?.let { it.sendsSince++ }
    }

    /** Takes in the rate-limit headers of an answer that arrived at [now]. A missing one is null. */
    fun update(limit: Int?, remaining: Int?, now: Instant) {
        // A limit of zero would never let another request go, and so never be corrected.
        if (limit != null && limit > 0) this.limit = limit
        if (remaining != null) reported = Reported(remaining, at = now)
    }

    /** Drops what AniList said is left. After a 429, only the wait it asks for counts. */
    fun forgetRemaining() {
        reported = null
    }

    /** How long after [now] the budget next grows without another answer, or null when nothing holds it down. */
    fun untilItGrows(now: Instant): Duration? {
        forgetOld(now)
        return listOfNotNull(sends.firstOrNull(), reported?.at).minOrNull()?.let { it + Window - now }
    }

    private fun forgetOld(now: Instant) {
        // When the device's clock is set back, the times recorded before lie in the future. They count as now, so a
        // wait never gets longer than a minute.
        for (index in sends.indices) if (sends[index] > now) sends[index] = now
        while (sends.isNotEmpty() && now - sends.first() >= Window) sends.removeFirst()
        reported?.let { if (it.at > now) it.at = now }
        if (reported?.let { now - it.at >= Window } == true) reported = null
    }

    /** AniList's own count: [remaining] requests left at [at], and what was sent after that. */
    private class Reported(val remaining: Int, var at: Instant, var sendsSince: Int = 0)

    private companion object {
        /** AniList's limit today, until its first answer tells. */
        const val INITIAL_LIMIT = 30
        const val RESERVE_DIVISOR = 3

        /** AniList counts requests per minute. */
        val Window = 1.minutes
    }
}
