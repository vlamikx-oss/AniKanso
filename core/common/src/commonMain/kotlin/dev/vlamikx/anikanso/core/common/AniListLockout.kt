// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.common

import kotlinx.coroutines.flow.StateFlow
import kotlin.time.Instant

/**
 * The wait AniList asks for after too many requests. Meanwhile no request is sent, and none fails for it either: a
 * screen with nothing to show counts down to [until] (ADR-0073).
 */
interface AniListLockout {
    /** When requests go out again, by the device's clock. Null when AniList hasn't asked the app to wait. */
    val until: StateFlow<Instant?>
}
