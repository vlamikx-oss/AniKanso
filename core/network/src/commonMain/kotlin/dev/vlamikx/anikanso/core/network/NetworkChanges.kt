// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.network

import dev.zacsweers.metro.Inject
import kotlinx.coroutines.awaitCancellation

/**
 * Tells one network from the next. What was sent over a network that is gone gets no answer, and nothing says so until
 * the timeout.
 */
interface NetworkChanges {

    /** Grows each time another network takes over, or the same one returns. */
    fun count(): Int

    /** Returns once [count] is no longer [seen]. */
    suspend fun awaitOtherThan(seen: Int)

    /** Whether the system believes there is a network now. It is the last to hear of one that goes. */
    fun isThere(): Boolean
}

/** For the Offline sample, which needs no network (ADR-0070), and for tests that don't ask about it. */
object SteadyNetwork : NetworkChanges {
    override fun count(): Int = 0
    override suspend fun awaitOtherThan(seen: Int) = awaitCancellation()
    override fun isThere(): Boolean = true
}

/** What a client tells about the network, in [reports], and what it hears of it, from [changes]. */
@Inject
class NetworkSignals(val reports: ConnectionReports, val changes: NetworkChanges) {
    companion object {
        /** For tests that don't ask about the network. */
        val None = NetworkSignals(IgnoredReports, SteadyNetwork)
    }
}
