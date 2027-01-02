// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.notifications.testing

import dev.vlamikx.anikanso.feature.notifications.api.NotificationKind
import dev.vlamikx.anikanso.feature.notifications.api.SystemNotification
import dev.vlamikx.anikanso.feature.notifications.api.SystemNotifier

/** Keeps what was posted and taken back, and shows nothing. */
class RecordingSystemNotifier : SystemNotifier {

    private val recorded = mutableListOf<SystemNotification>()
    private val recordedCancels = mutableListOf<NotificationKind>()

    /** Every notification posted so far, the oldest first, also those that were taken back. */
    val posted: List<SystemNotification> get() = recorded.toList()

    /** Each kind that was taken back by itself, the oldest first. */
    val cancelled: List<NotificationKind> get() = recordedCancels.toList()

    /** How often all were taken back. */
    var cancelAlls = 0
        private set

    /** What the user would see now, the newest last. */
    var shown: List<SystemNotification> = emptyList()
        private set

    override suspend fun post(notification: SystemNotification) {
        recorded += notification
        shown = shown.filterNot { it.kind == notification.kind && it.key == notification.key } + notification
    }

    override suspend fun cancel(kind: NotificationKind) {
        recordedCancels += kind
        shown = shown.filterNot { it.kind == kind }
    }

    override suspend fun cancelAll() {
        cancelAlls++
        shown = emptyList()
    }
}
