// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.common

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlin.coroutines.cancellation.CancellationException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.fail

class ResultExtTest {

    @Test
    fun runSuspendCatchingLetsACancellationPropagate() = runTest {
        val suspended = CompletableDeferred<Unit>()
        var captured: Result<Nothing>? = null
        val job = launch {
            captured = runSuspendCatching {
                suspended.complete(Unit)
                awaitCancellation()
            }
        }
        suspended.await()

        job.cancelAndJoin()

        assertNull(captured, "The cancellation was captured as a Result instead of being rethrown.")
    }

    @Test
    fun runSuspendCatchingCapturesAnyOtherFailure() {
        val failure = IllegalStateException("boom")

        val result = runSuspendCatching<Int> { throw failure }

        assertSame(failure, result.exceptionOrNull())
    }

    @Test
    fun mapFailureTurnsAFailureIntoAnAppError() {
        val failure = IllegalStateException("boom")

        val error = Result.failure<Int>(failure).mapFailure { AppError.Unknown(it) }.exceptionOrNull()

        assertIs<AppError.Unknown>(error)
        assertSame(failure, error.cause)
    }

    @Test
    fun mapFailureKeepsAFailureThatIsAlreadyAnAppError() {
        val notFound = AppError.NotFound()

        val result = Result.failure<Int>(notFound).mapFailure { AppError.Unknown(it) }

        assertSame(notFound, result.exceptionOrNull())
    }

    @Test
    fun mapFailureKeepsASuccess() {
        val result = Result.success(42).mapFailure { AppError.Unknown(it) }

        assertEquals(Result.success(42), result)
    }

    @Test
    fun onFailureOrRethrowHandsAFailureOfAnotherKindToTheAction() {
        val failure = IllegalStateException("boom")
        var handled: Throwable? = null

        Result.failure<Int>(failure).onFailureOrRethrow<IllegalArgumentException, Int> { handled = it }

        assertSame(failure, handled)
    }

    @Test
    fun onFailureOrRethrowRethrowsAFailureOfTheGivenKind() {
        val failure = IllegalArgumentException("boom")

        val thrown = assertFailsWith<IllegalArgumentException> {
            Result.failure<Int>(failure).onFailureOrRethrow<IllegalArgumentException, Int> {
                fail("The action ran for a failure that should have been rethrown.")
            }
        }

        assertSame(failure, thrown)
    }

    @Test
    fun onFailureIgnoreCancellationRethrowsACapturedCancellation() {
        val cancellation = CancellationException("cancelled")

        val thrown = assertFailsWith<CancellationException> {
            Result.failure<Int>(cancellation).onFailureIgnoreCancellation {
                fail("The action ran for a cancellation.")
            }
        }

        assertSame(cancellation, thrown)
    }
}
