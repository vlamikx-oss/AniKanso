// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.data

import dev.vlamikx.anikanso.core.common.SyncContext
import dev.vlamikx.anikanso.core.common.SyncOutcome
import dev.vlamikx.anikanso.core.common.SyncStep
import dev.vlamikx.anikanso.core.common.toSyncOutcome
import dev.vlamikx.anikanso.core.database.AppDatabase
import dev.vlamikx.anikanso.core.database.LibrarySyncEntity
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.flow.first
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours

/**
 * Keeps the Library as AniList has it. It fetches what changed, or everything when that is due or too much changed
 * (ADR-0072).
 */
@ContributesIntoSet(AppScope::class)
@Inject
internal class LibrarySyncStep(
    private val deltaWalk: LibraryDeltaWalk,
    private val fullFetch: LibraryFullFetch,
    private val database: AppDatabase,
    private val clock: Clock,
) : SyncStep {

    override val order: Int = 30

    override suspend fun run(context: SyncContext): SyncOutcome {
        val last = database.libraryDao().sync().first()
        if (last != null && !isFullFetchDue(context, last)) {
            val end = deltaWalk.run(context.viewerId, last, context.lane).getOrElse { return it.toSyncOutcome() }
            if (end == LibraryDeltaWalk.End.CaughtUp) return SyncOutcome.Done
        }
        return fullFetch.run(context.viewerId, context.lane).fold(
            onSuccess = { SyncOutcome.Done },
            onFailure = { it.toSyncOutcome() },
        )
    }

    private fun isFullFetchDue(context: SyncContext, last: LibrarySyncEntity): Boolean {
        if (context.full) return true
        // One from the future is due too: the device's clock was ahead then, and it could stay so for years.
        return clock.now() - last.lastFullFetchAt !in Duration.ZERO..<FULL_FETCH_EVERY
    }

    private companion object {
        val FULL_FETCH_EVERY = 24.hours
    }
}
