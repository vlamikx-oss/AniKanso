// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.common

import kotlin.coroutines.cancellation.CancellationException

/** [runCatching] for suspending code: a [CancellationException] is rethrown, never captured. */
@Suppress("TooGenericExceptionCaught") // Like runCatching, it captures every failure but a cancellation.
inline fun <T> runSuspendCatching(block: () -> T): Result<T> = try {
    Result.success(block())
} catch (e: CancellationException) {
    throw e
} catch (e: Throwable) {
    Result.failure(e)
}

/** Like [Result.onFailure], but rethrows a failure of type [E] instead of handing it to [action]. */
inline fun <reified E : Throwable, T> Result<T>.onFailureOrRethrow(action: (Throwable) -> Unit): Result<T> =
    onFailure { if (it is E) throw it else action(it) }

/**
 * Like [Result.onFailure], but never swallows a cancellation. For a `Result` that didn't come from
 * [runSuspendCatching] and so may hold a captured [CancellationException].
 */
inline fun <T> Result<T>.onFailureIgnoreCancellation(action: (Throwable) -> Unit = {}): Result<T> =
    onFailureOrRethrow<CancellationException, T>(action)

/** Maps any failure to an [AppError] with [mapper]. A failure that already is an [AppError] passes through unchanged. */
inline fun <T> Result<T>.mapFailure(mapper: (Throwable) -> AppError): Result<T> =
    fold(onSuccess = { Result.success(it) }, onFailure = { Result.failure(it as? AppError ?: mapper(it)) })
