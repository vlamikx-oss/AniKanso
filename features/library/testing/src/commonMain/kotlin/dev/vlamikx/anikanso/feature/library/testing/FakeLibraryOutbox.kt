// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.testing

import dev.vlamikx.anikanso.feature.library.api.FlushOutcome
import dev.vlamikx.anikanso.feature.library.api.LibraryOutbox
import dev.vlamikx.anikanso.feature.library.api.OutboxEvent
import dev.vlamikx.anikanso.feature.library.api.PendingEdits
import dev.vlamikx.anikanso.feature.library.api.SetAside
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlin.time.Duration

/** An Outbox that a test fills by setting [pending]. A flush that ends with [FlushOutcome.Done] empties it. */
class FakeLibraryOutbox : LibraryOutbox {

    override val pending = MutableStateFlow<PendingEdits?>(null)

    /** What can still be undone. [settleRemovals] makes it [pending]. */
    var undoable: PendingEdits? = null

    override val events = MutableSharedFlow<OutboxEvent>()

    /** How every flush ends. */
    var outcome: FlushOutcome = FlushOutcome.Done

    /** How long every flush takes. */
    var flushesFor: Duration = Duration.ZERO

    private val recorded = mutableListOf<Boolean>()

    /** Whether someone waited for it, for every flush so far, the oldest first. */
    val flushes: List<Boolean> get() = recorded.toList()

    private val recordedBack = mutableListOf<SetAside>()

    /** What was to be brought back so far, the oldest first. */
    val broughtBack: List<SetAside> get() = recordedBack.toList()

    override fun settleRemovals() {
        undoable?.let { pending.value = it }
        undoable = null
    }

    override suspend fun bringBack(what: SetAside) {
        recordedBack += what
    }

    override suspend fun flush(someoneWaits: Boolean): FlushOutcome {
        recorded += someoneWaits
        delay(flushesFor)
        if (outcome == FlushOutcome.Done) pending.value = null
        return outcome
    }
}
