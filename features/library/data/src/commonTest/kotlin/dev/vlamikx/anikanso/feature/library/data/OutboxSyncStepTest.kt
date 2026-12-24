// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.data

import dev.vlamikx.anikanso.core.common.SyncOutcome
import dev.vlamikx.anikanso.core.common.SyncOutcome.TemporaryFailure
import dev.vlamikx.anikanso.core.common.SyncOutcome.TemporaryFailure.Reason
import dev.vlamikx.anikanso.feature.library.api.FlushOutcome
import dev.vlamikx.anikanso.feature.library.testing.FakeLibraryOutbox
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

/** What a flush means for the Sync that starts with it. */
class OutboxSyncStepTest {

    private val outbox = FakeLibraryOutbox()
    private val step = OutboxSyncStep(outbox)

    @Test
    fun onlyWhatWouldStopEveryStepStopsTheSync() = runTest {
        val expected = mapOf(
            FlushOutcome.Done to SyncOutcome.Done,
            FlushOutcome.SomeLeft to SyncOutcome.Done,
            FlushOutcome.Offline to TemporaryFailure(Reason.Offline),
            FlushOutcome.NotAnswering to TemporaryFailure(Reason.NotAnswering),
            FlushOutcome.NotLoggedIn to SyncOutcome.TokenRefused,
        )
        assertEquals(FlushOutcome.entries.toSet(), expected.keys)
        for ((flush, sync) in expected) {
            outbox.outcome = flush
            assertEquals(sync, step.run(background), "$flush")
        }
    }

    @Test
    fun itRunsFirstInTheSyncsLane() = runTest {
        step.run(background)
        step.run(person)
        step.run(background.copy(firstAfterLogin = true))

        assertEquals(listOf(false, true, true), outbox.flushes)
        assertEquals(10, step.order)
    }
}
