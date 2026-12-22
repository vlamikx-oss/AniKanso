// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.common

import kotlinx.datetime.TimeZone

/**
 * The time zone that calendar dates are read in, such as "airs today". It's a function, because the device's zone can
 * change while the app runs: ask again for each date instead of keeping the answer.
 *
 * Code takes this and a `kotlin.time.Clock` from the dependency graph and never reads the system's own, so a test
 * decides what time it is, and where (ADR-0078).
 */
fun interface TimeZoneProvider {
    operator fun invoke(): TimeZone
}
