// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.ui

import app.cash.turbine.test
import dev.vlamikx.anikanso.core.common.AniListLockout
import dev.vlamikx.anikanso.core.testing.TestStart
import dev.vlamikx.anikanso.core.testing.testClock
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

@OptIn(ExperimentalCoroutinesApi::class) // The virtual clock's time.
class AniListCountdownTest {

    private val lockout = FakeAniListLockout()

    @Test
    fun countsEverySecondDownToTheEndOfTheLockout() = runTest {
        lockout.until.value = TestStart + 42.seconds

        lockout.countdown(testClock()).test {
            for (left in 42 downTo 1) {
                assertEquals(left.seconds, awaitItem())
                assertEquals(42 - left, elapsedSeconds())
            }
            assertEquals(null, awaitItem())
            assertEquals(42, elapsedSeconds())
            expectNoEvents()
        }
    }

    @Test
    fun aStartedSecondCountsAsAWholeOne() = runTest {
        lockout.until.value = TestStart + 1500.milliseconds

        lockout.countdown(testClock()).test {
            assertEquals(2.seconds, awaitItem())
            assertEquals(1.seconds, awaitItem())
            assertEquals(500, currentTime)
            assertEquals(null, awaitItem())
            assertEquals(1500, currentTime)
        }
    }

    @Test
    fun aLaterEndReplacesTheCountdown() = runTest {
        lockout.countdown(testClock()).test {
            assertEquals(null, awaitItem())

            lockout.until.value = TestStart + 10.seconds
            assertEquals(10.seconds, awaitItem())

            lockout.until.value = TestStart + 60.seconds
            assertEquals(60.seconds, awaitItem())

            lockout.until.value = null
            assertEquals(null, awaitItem())
            expectNoEvents()
        }
    }

    @Test
    fun anEndAlreadyPastShowsNothing() = runTest {
        lockout.until.value = TestStart - 1.seconds

        lockout.countdown(testClock()).test {
            assertEquals(null, awaitItem())
            expectNoEvents()
        }
    }

    private fun TestScope.elapsedSeconds(): Int = (currentTime / 1000).toInt()
}

private class FakeAniListLockout : AniListLockout {
    override val until = MutableStateFlow<Instant?>(null)
}
