// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.data

import dev.vlamikx.anikanso.core.common.Lane
import dev.vlamikx.anikanso.core.common.SyncContext
import dev.vlamikx.anikanso.core.common.SyncOutcome
import dev.vlamikx.anikanso.core.common.SyncOutcome.TemporaryFailure
import dev.vlamikx.anikanso.core.common.SyncOutcome.TemporaryFailure.Reason
import dev.vlamikx.anikanso.core.common.SyncStep
import dev.vlamikx.anikanso.feature.library.api.FlushOutcome
import dev.vlamikx.anikanso.feature.library.api.LibraryOutbox
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.Inject

/** Sends the Pending edits before anything is fetched, so that the other steps already get what they changed. */
@ContributesIntoSet(AppScope::class)
@Inject
internal class OutboxSyncStep(private val outbox: LibraryOutbox) : SyncStep {

    override val order: Int = 10

    override suspend fun run(context: SyncContext): SyncOutcome =
        when (outbox.flush(someoneWaits = context.lane == Lane.Now)) {
            // What is left has been logged, and it doesn't keep the other steps from their work.
            FlushOutcome.Done, FlushOutcome.SomeLeft -> SyncOutcome.Done

            FlushOutcome.Offline -> TemporaryFailure(Reason.Offline)

            FlushOutcome.NotAnswering -> TemporaryFailure(Reason.NotAnswering)

            FlushOutcome.NotLoggedIn -> SyncOutcome.TokenRefused
        }
}
