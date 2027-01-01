// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.app.shared

import dev.vlamikx.anikanso.feature.notifications.testing.RecordingSystemNotifier
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class PostedNotificationsTest {

    @Test
    fun aLogoutTakesEveryNotificationBackOnceTheDataIsDeleted() = runTest {
        val notifier = RecordingSystemNotifier()
        val posted = PostedNotifications { notifier }

        posted.cancelRunning()
        posted.stopScheduled()
        assertEquals(0, notifier.cancelAlls)
        posted.clearShown()

        assertEquals(1, notifier.cancelAlls)
    }
}
