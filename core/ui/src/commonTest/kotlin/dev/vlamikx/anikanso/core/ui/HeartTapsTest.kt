// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.ui

import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.resources.generated.resources.Res
import dev.vlamikx.anikanso.core.resources.generated.resources.favourite_failed
import dev.vlamikx.anikanso.core.resources.generated.resources.refresh_failed
import dev.vlamikx.anikanso.core.resources.generated.resources.retry
import dev.vlamikx.anikanso.core.testing.TestDispatcherProvider
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class) // `runCurrent`.
class HeartTapsTest {

    private val posted = mutableListOf<AppMessage>()
    private val toggled = mutableListOf<String>()
    private var result: Result<Unit> = Result.success(Unit)
    private var lapsed = false
    private var logins = 0

    @Test
    fun aToggleThatWorksSaysNothing() = runTest {
        tap(taps(), "a")

        assertEquals(listOf("a"), toggled)
        assertEquals(emptyList(), posted)
    }

    @Test
    fun aFailureSaysSoAndRetryTapsAgain() = runTest {
        result = Result.failure(AppError.NotAnswering())
        tap(taps(), "a")

        val message = posted.single()
        assertEquals(MessageText.Plain(Res.string.favourite_failed), message.text)
        assertEquals(Res.string.retry, message.action?.label)

        result = Result.success(Unit)
        message.action?.run()
        runCurrent()
        assertEquals(listOf("a", "a"), toggled)
        assertEquals(1, posted.size)
    }

    @Test
    fun anOrderThatIsNotSavedSaysSoInItsOwnWords() = runTest {
        taps().tap("kind", { Result.failure(AppError.NotAnswering()) }, failed = Res.string.refresh_failed) { logins++ }
        runCurrent()

        assertEquals(MessageText.Plain(Res.string.refresh_failed), posted.single().text)
    }

    /** "Retry" would undo that tap. */
    @Test
    fun theNextTapOfTheSameHeartEndsTheOffer() = runTest {
        val taps = taps()
        result = Result.failure(AppError.NotAnswering())
        tap(taps, "a")
        val offer = checkNotNull(posted.single().owner)

        result = Result.success(Unit)
        tap(taps, "b")
        assertEquals(true, offer.isActive)

        tap(taps, "a")
        assertEquals(false, offer.isActive)
    }

    @Test
    fun anOfferEndsWhenSomethingElseBegins() = runTest {
        val taps = taps()
        result = Result.failure(AppError.NotAnswering())
        tap(taps, "a")

        taps.endOffer("a")

        assertEquals(false, posted.single().owner?.isActive)
    }

    @Test
    fun aLapsedSessionTogglesNothing() = runTest {
        lapsed = true
        tap(taps(), "a")

        assertEquals(emptyList(), toggled)
        assertEquals(1, logins)
    }

    @Test
    fun aRefusedTokenAsksForTheLoginToo() = runTest {
        result = Result.failure(AppError.TokenRefused())
        tap(taps(), "a")

        assertEquals(1, logins)
        assertEquals(emptyList(), posted)
    }

    private fun TestScope.taps() =
        HeartTaps({ posted += it }, TestDispatcherProvider(StandardTestDispatcher(testScheduler))) { lapsed }

    private fun TestScope.tap(taps: HeartTaps, heart: String) {
        taps.tap(
            target = heart,
            toggle = {
                toggled += heart
                result
            },
            onLapsed = { logins++ },
        )
        runCurrent()
    }
}
