// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.auth.data

import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.common.SyncContext
import dev.vlamikx.anikanso.core.common.SyncOutcome
import dev.vlamikx.anikanso.core.common.SyncStep
import dev.vlamikx.anikanso.core.common.toSyncOutcome
import dev.vlamikx.anikanso.core.database.AppDatabase
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.Inject

/** Keeps the Viewer and their Viewer options as AniList has them. Later steps read them from the database. */
@ContributesIntoSet(AppScope::class)
@Inject
internal class ViewerSyncStep(
    private val remote: ViewerRemoteDataSource,
    private val database: AppDatabase,
    private val saves: OptionSaves,
) : SyncStep {

    override val order: Int = 20

    override suspend fun run(context: SyncContext): SyncOutcome {
        while (true) {
            val savesBefore = saves.count
            val viewer = remote.viewer(context.lane).getOrElse { return it.toSyncOutcome() }
            // Someone else logged in while the request was on its way. Their own Sync stores them.
            if (viewer.id != context.viewerId) return SyncOutcome.Rejected(AppError.Unknown())
            // A Viewer option changed meanwhile: the answer may be from before that, and would undo it here. Ask again.
            if (saves.writeUnlessChanged(savesBefore) {
                    database.viewerWriteDao().replace(viewer)
                }
            ) {
                return SyncOutcome.Done
            }
        }
    }
}
