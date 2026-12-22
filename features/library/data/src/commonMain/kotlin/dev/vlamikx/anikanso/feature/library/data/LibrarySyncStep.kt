// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.data

import dev.vlamikx.anikanso.core.common.SyncContext
import dev.vlamikx.anikanso.core.common.SyncOutcome
import dev.vlamikx.anikanso.core.common.SyncStep
import dev.vlamikx.anikanso.core.common.toSyncOutcome
import dev.vlamikx.anikanso.core.database.AppDatabase
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.flow.first
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours

/** Keeps the Library as AniList has it. For now it only fetches all of it, when that is due (ADR-0072). */
@ContributesIntoSet(AppScope::class)
@Inject
internal class LibrarySyncStep(
    private val fullFetch: LibraryFullFetch,
    private val database: AppDatabase,
    private val clock: Clock,
) : SyncStep {

    override val order: Int = 30

    override suspend fun run(context: SyncContext): SyncOutcome {
        if (!isFullFetchDue(context)) return SyncOutcome.Done
        return fullFetch.run(context.viewerId, context.lane).fold(
            onSuccess = { SyncOutcome.Done },
            onFailure = { it.toSyncOutcome() },
        )
    }

    private suspend fun isFullFetchDue(context: SyncContext): Boolean {
        if (context.full || context.firstAfterLogin || context.startedByPerson) return true
        val last = database.libraryDao().sync().first() ?: return true
        // One from the future is due too: the device's clock was ahead then, and it could stay so for years.
        return clock.now() - last.lastFullFetchAt !in Duration.ZERO..<FULL_FETCH_EVERY
    }

    private companion object {
        val FULL_FETCH_EVERY = 24.hours
    }
}
