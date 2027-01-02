// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.app.shared

import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Instant

/**
 * Runs with [running], and was ahead of it by [suspended] all along once that is set. So it does what the clock of a
 * suspended computer does: it goes on, and the app's timers don't.
 */
internal class SuspendableClock(private val running: Clock) : Clock {
    var suspended = Duration.ZERO
    override fun now(): Instant = running.now() + suspended
}
