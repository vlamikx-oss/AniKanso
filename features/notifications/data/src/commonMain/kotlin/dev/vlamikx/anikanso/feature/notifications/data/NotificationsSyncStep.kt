// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.notifications.data

import dev.vlamikx.anikanso.core.common.SyncContext
import dev.vlamikx.anikanso.core.common.SyncOutcome
import dev.vlamikx.anikanso.core.common.SyncStep
import dev.vlamikx.anikanso.feature.notifications.domain.PostAiringNotificationsUseCase
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.Inject

/** Posts the Airing notifications that are due, once the step before it has stored what aired (ADR-0075). */
@ContributesIntoSet(AppScope::class)
@Inject
internal class NotificationsSyncStep(private val postAiringNotifications: PostAiringNotificationsUseCase) : SyncStep {

    override val order: Int = 50

    override suspend fun run(context: SyncContext): SyncOutcome {
        postAiringNotifications()
        return SyncOutcome.Done
    }
}
