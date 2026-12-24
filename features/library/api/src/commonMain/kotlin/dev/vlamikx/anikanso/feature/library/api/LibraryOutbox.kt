// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.api

import kotlinx.coroutines.flow.Flow
import kotlin.time.Instant

/** Where the Viewer's Pending edits wait until AniList has them (ADR-0066). */
interface LibraryOutbox {

    /** What waits, now and each time that changes. Null when nothing does. */
    val pending: Flow<PendingEdits?>
}

/** The [count] of Library entries with a Pending edit. The change that waits the longest was made at [oldestEditedAt]. */
data class PendingEdits(val count: Int, val oldestEditedAt: Instant)
