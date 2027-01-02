// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.app.shared

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts.RequestPermission
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import dev.vlamikx.anikanso.core.common.BuildInfo
import dev.vlamikx.anikanso.core.common.DispatcherProvider
import dev.vlamikx.anikanso.core.common.Sync
import dev.vlamikx.anikanso.core.model.SessionState
import dev.vlamikx.anikanso.feature.auth.api.Session
import dev.vlamikx.anikanso.feature.settings.api.DeviceSettings
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Says when to ask for the permission to post notifications: once, after the first Sync that ends with a Viewer logged
 * in, whoever logs in later (ADR-0075).
 */
@SingleIn(AppScope::class)
@Inject
class NotificationPermission(
    private val session: Session,
    private val sync: () -> Sync,
    private val settings: DeviceSettings,
    private val buildInfo: BuildInfo,
    private val dispatchers: DispatcherProvider,
) {
    /** Whether the app asked since it started. It counts even when the Setting can't be saved, such as on a full disk. */
    @Volatile
    private var askedNow = false

    /** Returns once it is time to ask, which is never in the Offline sample: it posts nothing. */
    internal suspend fun awaitDue() {
        if (buildInfo.offlineSample || askedNow) awaitCancellation()
        // The first to ask for it makes the whole Sync, which takes too long for the main thread.
        withContext(dispatchers.default) {
            combine(session.state, sync().status, settings.notificationPermissionAsked) { state, status, asked ->
                state is SessionState.LoggedIn && status.lastFinishedAt != null && !asked
            }.first { it }
        }
    }

    /** Keeps the app from asking again. */
    internal suspend fun setAsked() {
        askedNow = true
        settings.setNotificationPermissionAsked(true)
    }
}

/**
 * Lets [activity] ask for the permission to post notifications, when it is time and while it is in front. Call it in each
 * `onCreate`. Before Android 13 there is nothing to ask for.
 */
fun askForNotifications(activity: ComponentActivity, graph: AppGraph) =
    askForNotifications(activity, graph.notificationPermission)

internal fun askForNotifications(activity: ComponentActivity, permission: NotificationPermission) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
    // Whatever the answer is, the system knows it, and the notifier asks there.
    val request = activity.registerForActivityResult(RequestPermission()) {}
    activity.lifecycleScope.launch {
        activity.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            permission.awaitDue()
            if (ContextCompat.checkSelfPermission(activity, Manifest.permission.POST_NOTIFICATIONS) !=
                PackageManager.PERMISSION_GRANTED
            ) {
                request.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
            // Also when it was granted before: whoever turns it off later mustn't be asked. The question pauses the
            // activity, which cancels this.
            withContext(NonCancellable) { permission.setAsked() }
        }
    }
}
