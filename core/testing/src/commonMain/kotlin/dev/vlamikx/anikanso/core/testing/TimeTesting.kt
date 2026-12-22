// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.testing

import dev.vlamikx.anikanso.core.common.TimeZoneProvider
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.datetime.FixedOffsetTimeZone
import kotlinx.datetime.TimeZone
import kotlinx.datetime.UtcOffset
import kotlin.time.Clock
import kotlin.time.Instant
import kotlin.time.asClock

/**
 * A clock on the test's virtual time, which shows [start] now. `advanceTimeBy` moves it together with every pending
 * `delay` (ADR-0078).
 */
@OptIn(ExperimentalCoroutinesApi::class) // The virtual time source, kept inside this module.
fun TestScope.testClock(start: Instant = TestStart): Clock = testScheduler.timeSource.asClock(start)

/** When a test starts, unless it says otherwise. In [TestTimeZone] it's already the next day. */
val TestStart: Instant = Instant.parse("2026-01-15T18:00:00Z")

/** The test's time zone: nine hours ahead of UTC all year, so a date read in UTC by mistake comes out wrong. */
val TestTimeZone: TimeZone = FixedOffsetTimeZone(UtcOffset(hours = 9))

/** Always [TestTimeZone]. */
val TestTimeZoneProvider: TimeZoneProvider = TimeZoneProvider { TestTimeZone }
