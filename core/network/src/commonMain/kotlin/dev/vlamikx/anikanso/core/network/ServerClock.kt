// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.network

import kotlin.time.Duration

/**
 * How far AniList's clock is from the device's. A time read on the device is comparable with one AniList wrote only
 * after [offset] is added to it (ADR-0066).
 */
interface ServerClock {
    /**
     * AniList's time minus the device's, by the last answer's `Date` header, which counts whole seconds. Null until
     * AniList has answered once.
     */
    val offset: Duration?
}
