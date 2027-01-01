// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.app.shared

import android.Manifest
import android.os.Build
import android.os.Bundle
import android.os.Looper
import androidx.activity.ComponentActivity
import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.common.BuildInfo
import dev.vlamikx.anikanso.core.common.SyncOutcome
import dev.vlamikx.anikanso.core.common.SyncStatus
import dev.vlamikx.anikanso.core.model.SessionState
import dev.vlamikx.anikanso.core.testing.FakeSync
import dev.vlamikx.anikanso.core.testing.TestDispatcherProvider
import dev.vlamikx.anikanso.core.testing.TestStart
import dev.vlamikx.anikanso.feature.auth.testing.FakeSession
import dev.vlamikx.anikanso.feature.settings.testing.FakeDeviceSettings
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** When the app asks for the permission to post notifications (ADR-0075). */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Build.VERSION_CODES.CINNAMON_BUN])
class NotificationPermissionTest {

    private val session = FakeSession()
    private val sync = FakeSync()
    private val settings = FakeDeviceSettings()

    @Test
    fun `it asks once the first Sync after a login has ended, and never again`() {
        val activity = open()
        assertFalse(activity.asks(), "a Guest")

        session.state.value = SessionState.LoggedIn(7)
        sync.status.value = SyncStatus(running = true)
        assertFalse(activity.asks(), "the Sync runs")

        sync.status.value = Finished
        assertTrue(activity.asks())
        assertTrue(settings.notificationPermissionAsked.value)

        // They refused, and someone logs in after a logout.
        activity.pause().stop().destroy()
        session.state.value = SessionState.Guest
        sync.status.value = SyncStatus()
        val next = open()
        session.state.value = SessionState.LoggedIn(8)
        sync.status.value = Finished
        assertFalse(next.asks())
    }

    @Test
    fun `it doesn't ask after a Sync that failed for now`() {
        session.state.value = SessionState.LoggedIn(7)
        sync.status.value = SyncStatus(
            lastOutcome = SyncOutcome.TemporaryFailure(SyncOutcome.TemporaryFailure.Reason.Offline),
        )

        assertFalse(open().asks())
    }

    @Test
    fun `it waits until the app is in front`() {
        val activity = open().pause()
        session.state.value = SessionState.LoggedIn(7)
        sync.status.value = Finished
        assertFalse(activity.asks())
        assertFalse(settings.notificationPermissionAsked.value)

        assertTrue(activity.resume().asks())
    }

    @Test
    fun `it doesn't ask for what it has, nor once that is turned off later`() {
        shadowOf(RuntimeEnvironment.getApplication()).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        session.state.value = SessionState.LoggedIn(7)
        sync.status.value = Finished

        assertFalse(open().asks())
        assertTrue(settings.notificationPermissionAsked.value)
    }

    @Test
    fun `it asks once even when that can't be saved`() {
        settings.failure = AppError.Unknown()
        session.state.value = SessionState.LoggedIn(7)
        sync.status.value = Finished
        assertTrue(open().asks())

        val next = Robolectric.buildActivity(AskingActivity::class.java).setup()
        assertFalse(next.asks())
    }

    @Test
    fun `the Offline sample doesn't ask, because it posts nothing`() {
        session.state.value = SessionState.LoggedIn(7)
        sync.status.value = Finished

        assertFalse(open(offlineSample = true).asks())
    }

    @Test
    @Config(sdk = [Build.VERSION_CODES.S])
    fun `there is nothing to ask for before Android 13`() {
        session.state.value = SessionState.LoggedIn(7)
        sync.status.value = Finished

        assertFalse(open().asks())
        assertFalse(settings.notificationPermissionAsked.value)
    }

    private fun open(offlineSample: Boolean = false): ActivityController<AskingActivity> {
        permission = NotificationPermission(
            session,
            { sync },
            settings,
            BuildInfo(
                debug = true,
                offlineSample = offlineSample,
                aniListClientId = "1",
                versionName = "0.1.0",
                versionCode = 1000,
            ),
            TestDispatcherProvider(UnconfinedTestDispatcher()),
        )
        return Robolectric.buildActivity(AskingActivity::class.java).setup()
    }

    private fun ActivityController<AskingActivity>.asks(): Boolean {
        shadowOf(Looper.getMainLooper()).idle()
        val asked = shadowOf(get()).lastRequestedPermission ?: return false
        assertEquals(listOf(Manifest.permission.POST_NOTIFICATIONS), asked.requestedPermissions.toList())
        return true
    }
}

private val Finished = SyncStatus(lastOutcome = SyncOutcome.Done, lastFinishedAt = TestStart)

private lateinit var permission: NotificationPermission

/** Does what `MainActivity` does. */
class AskingActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        askForNotifications(this, permission)
    }
}
