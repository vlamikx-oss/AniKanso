// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.network

import kotlin.time.Duration
import kotlin.time.Instant

/**
 * A stretch of time in which requests wait, because AniList asked for it or isn't answering.
 *
 * It isn't safe to call from several threads at once. Pass the same clock's time to every function.
 */
internal class Pause {

    private var start: Instant? = null
    private var length = Duration.ZERO

    /** Pauses for [length] from [now]. A pause that already lasts longer stays as it is. */
    fun atLeast(length: Duration, now: Instant) {
        if (length <= left(now)) return
        start = now
        this.length = length
    }

    fun end() {
        start = null
    }

    /** How long the pause still lasts at [now]. Zero when there is none. */
    fun left(now: Instant): Duration {
        val from = start ?: return Duration.ZERO
        // When the device's clock is set back, the start lies in the future. It counts as now, so the pause never gets
        // longer than it was meant to be.
        if (from > now) start = now
        val left = minOf(from, now) + length - now
        if (left.isPositive()) return left
        // Forgotten, or setting the clock back would start it again.
        end()
        return Duration.ZERO
    }
}
