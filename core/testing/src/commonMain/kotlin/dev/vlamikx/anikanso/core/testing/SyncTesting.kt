// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.testing

import dev.vlamikx.anikanso.core.common.Sync
import dev.vlamikx.anikanso.core.common.SyncOutcome
import dev.vlamikx.anikanso.core.common.SyncStatus
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow

/** Counts the Syncs that were asked for. Each runs until the test ends it with [finish]. */
class FakeSync : Sync {

    override val status = MutableStateFlow(SyncStatus())

    var asked = 0
        private set

    private var running = CompletableDeferred<SyncOutcome?>()

    override suspend fun syncNow(): SyncOutcome? {
        asked++
        status.value = status.value.copy(running = true)
        return running.await()
    }

    fun finish(outcome: SyncOutcome?) {
        status.value = SyncStatus(running = false, lastOutcome = outcome)
        running.complete(outcome)
        running = CompletableDeferred()
    }
}
