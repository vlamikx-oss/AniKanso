// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.app.shared

import dev.vlamikx.anikanso.core.testing.TestStart
import dev.vlamikx.anikanso.feature.library.api.FlushOutcome
import dev.vlamikx.anikanso.feature.library.api.LibraryOutbox
import dev.vlamikx.anikanso.feature.library.api.PendingEdits
import dev.vlamikx.anikanso.feature.library.testing.FakeLibraryOutbox
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/** The grace that the desktop app gives the Outbox once its window is closed (ADR-0071). */
class SendBeforeExitTest {

    private val outbox = FakeLibraryOutbox()

    @Test
    fun `without an edit it exits at once`() = runTest {
        assertEquals(Duration.ZERO, timeOf { outbox.sendBeforeExit() })
        assertEquals(emptyList(), outbox.flushes)
    }

    @Test
    fun `it exits as soon as the edits are sent, or can't be`() = runTest {
        outbox.flushesFor = 2.seconds
        for (outcome in FlushOutcome.entries) {
            outbox.outcome = outcome
            outbox.pending.value = PendingEdits(count = 1, oldestEditedAt = TestStart)

            assertEquals(2.seconds, timeOf { outbox.sendBeforeExit() }, "$outcome")
        }
        assertEquals(List(FlushOutcome.entries.size) { false }, outbox.flushes)
    }

    @Test
    fun `it exits after 5 seconds in any case`() = runTest {
        outbox.pending.value = PendingEdits(count = 1, oldestEditedAt = TestStart)
        outbox.flushesFor = 1.minutes

        assertEquals(5.seconds, timeOf { outbox.sendBeforeExit() })
    }

    @Test
    fun `an Outbox that can't be read doesn't keep it from exiting`() = runTest {
        val broken = object : LibraryOutbox by outbox {
            override val pending = flow<PendingEdits?> { error("The database can't be opened.") }
        }

        assertEquals(Duration.ZERO, timeOf { broken.sendBeforeExit() })
    }

    @OptIn(ExperimentalCoroutinesApi::class) // The virtual time.
    private suspend fun TestScope.timeOf(block: suspend () -> Unit): Duration {
        val before = currentTime
        block()
        return (currentTime - before).milliseconds
    }
}
