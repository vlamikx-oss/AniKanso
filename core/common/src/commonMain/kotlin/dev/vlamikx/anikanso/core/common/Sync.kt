// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.common

import kotlinx.coroutines.flow.StateFlow
import kotlin.time.Instant

/** The Sync as a screen sees it. The Composition root binds it to the runner of every [SyncStep]. */
interface Sync {

    val status: StateFlow<SyncStatus>

    /**
     * Syncs everything because a person asked for it, and returns how it ended. During another Sync it waits for that
     * one and runs after it, once for everyone who asked meanwhile. Null when no Viewer is logged in, so nothing ran.
     *
     * Whoever stops waiting doesn't stop the Sync.
     */
    suspend fun syncNow(): SyncOutcome?
}

/** What the Viewer's Syncs since the app started came to. It is kept in memory alone. */
data class SyncStatus(
    val running: Boolean = false,
    /** How the last one ended. Null before the first. */
    val lastOutcome: SyncOutcome? = null,
    /** When the last one ended that neither a [SyncOutcome.TemporaryFailure] nor a logout stopped. */
    val lastFinishedAt: Instant? = null,
)
