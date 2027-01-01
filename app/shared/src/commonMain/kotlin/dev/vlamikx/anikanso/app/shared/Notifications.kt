// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.app.shared

import dev.vlamikx.anikanso.core.common.ViewerWork
import dev.vlamikx.anikanso.feature.notifications.api.NotificationKind
import dev.vlamikx.anikanso.feature.notifications.api.SystemNotification
import dev.vlamikx.anikanso.feature.notifications.api.SystemNotifier
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.Inject

/** Posts nothing. The Offline sample has it, because its titles are invented (ADR-0070). */
internal object SilentNotifier : SystemNotifier {
    override suspend fun post(notification: SystemNotification) = Unit

    override suspend fun cancel(kind: NotificationKind) = Unit

    override suspend fun cancelAll() = Unit
}

/** Takes the Viewer's notifications back at their logout (ADR-0075). */
@ContributesIntoSet(AppScope::class)
@Inject
class PostedNotifications(private val notifier: () -> SystemNotifier) : ViewerWork {
    override suspend fun clearShown() = notifier().cancelAll()
}
