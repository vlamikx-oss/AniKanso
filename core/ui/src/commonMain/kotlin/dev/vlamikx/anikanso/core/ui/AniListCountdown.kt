// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.ui

import androidx.compose.runtime.staticCompositionLocalOf
import dev.vlamikx.anikanso.core.common.AniListLockout
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.transformLatest
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.nanoseconds
import kotlin.time.Duration.Companion.seconds

/**
 * How long AniList still wants the app to wait: whole seconds, a started one counted as whole, once a second until the
 * lockout ends. Null while there is no lockout.
 */
@OptIn(ExperimentalCoroutinesApi::class) // `transformLatest`: a new end drops the countdown to the old one.
fun AniListLockout.countdown(clock: Clock): Flow<Duration?> = until.transformLatest { end ->
    while (end != null) {
        val left = end - clock.now()
        if (left <= Duration.ZERO) break
        val fullSeconds = (left - 1.nanoseconds).inWholeSeconds
        emit((fullSeconds + 1).seconds)
        delay(left - fullSeconds.seconds)
    }
    emit(null)
}

/**
 * The [countdown] that every [LoadingMessage] shows. The Composition root provides it, so no screen has to know about
 * the lockout. Without it, as in a preview, there is none.
 */
val LocalAniListCountdown = staticCompositionLocalOf<Flow<Duration?>> { flowOf(null) }
