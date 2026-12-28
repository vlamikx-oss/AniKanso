// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.profile.data

import dev.vlamikx.anikanso.core.common.Lane
import dev.vlamikx.anikanso.core.common.SyncContext
import dev.vlamikx.anikanso.core.common.SyncOutcome
import dev.vlamikx.anikanso.core.common.SyncStep
import dev.vlamikx.anikanso.core.common.toSyncOutcome
import dev.vlamikx.anikanso.core.database.AppDatabase
import dev.vlamikx.anikanso.core.database.CacheTtl
import dev.vlamikx.anikanso.core.database.isFresh
import dev.vlamikx.anikanso.core.model.FavouriteKind
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.Inject
import kotlin.time.Clock

/**
 * Keeps the Viewer's Favourites: it fetches the kinds that are old, and all of them after a login. They can always wait,
 * whoever started the Sync, because a tab that is opened fetches its own.
 */
@ContributesIntoSet(AppScope::class)
@Inject
internal class FavouritesSyncStep(
    private val fetch: FavouritesFetch,
    private val database: AppDatabase,
    private val clock: Clock,
) : SyncStep {

    override val order: Int = 60

    override suspend fun run(context: SyncContext): SyncOutcome {
        val due = if (context.firstAfterLogin) FavouriteKind.entries.toSet() else oldKinds()
        if (due.isEmpty()) return SyncOutcome.Done
        return fetch.run(context.viewerId, due, Lane.Later).fold(
            onSuccess = { SyncOutcome.Done },
            onFailure = { it.toSyncOutcome() },
        )
    }

    private suspend fun oldKinds(): Set<FavouriteKind> {
        val now = clock.now()
        val fresh = database.favouriteDao().syncs().filter { isFresh(it.fetchedAt, CacheTtl.Favourites, now) }
        return FavouriteKind.entries.toSet() - fresh.map { it.kind }.toSet()
    }
}
