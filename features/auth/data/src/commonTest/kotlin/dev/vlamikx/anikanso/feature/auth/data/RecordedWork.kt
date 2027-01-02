// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.auth.data

import dev.vlamikx.anikanso.core.common.ViewerWork
import dev.vlamikx.anikanso.core.model.SessionState
import kotlinx.coroutines.delay
import kotlin.time.Duration

/** Records each call, with the Session and the id of the Viewer in the database as [current] gives them then. */
internal class RecordedWork(private val current: suspend () -> Pair<SessionState, Int?>) : ViewerWork {

    data class Call(val name: String, val session: SessionState, val storedViewerId: Int?)

    val calls = mutableListOf<Call>()

    /** What every call fails with, once it is recorded. */
    var failure: Exception? = null

    /** How long it takes until nothing runs any more. */
    var takes: Duration = Duration.ZERO

    override suspend fun cancelRunning() {
        record("cancelRunning")
        delay(takes)
    }

    override suspend fun stopScheduled() = record("stopScheduled")

    override suspend fun clearShown() = record("clearShown")

    override suspend fun prepareLogin() = record("prepareLogin")

    private suspend fun record(name: String) {
        val (session, viewerId) = current()
        calls += Call(name, session, viewerId)
        failure?.let { throw it }
    }
}
