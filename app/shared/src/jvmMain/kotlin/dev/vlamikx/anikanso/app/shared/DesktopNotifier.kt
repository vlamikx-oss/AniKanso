// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.app.shared

import androidx.navigation3.runtime.NavKey
import co.touchlab.kermit.Logger
import dev.vlamikx.anikanso.core.common.DispatcherProvider
import dev.vlamikx.anikanso.core.common.runSuspendCatching
import dev.vlamikx.anikanso.feature.notifications.api.NotificationKind
import dev.vlamikx.anikanso.feature.notifications.api.SystemNotification
import dev.vlamikx.anikanso.feature.notifications.api.SystemNotifier
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.freedesktop.dbus.exceptions.DBusExecutionException
import java.util.concurrent.ConcurrentHashMap

/**
 * Posts through the desktop's own notifications, on the session [bus] (ADR-0071). A click gives the notification's
 * screen to [onClick]. It knows only what this process posted: the desktop gives an id to another app later.
 */
internal class DesktopNotifier(
    private val bus: SessionBus,
    private val dispatchers: DispatcherProvider,
    private val onClick: (NavKey) -> Unit,
) : SystemNotifier {

    /** What may still show, by the desktop's id. The thread of the bus reads it too. */
    private val shown = ConcurrentHashMap<Long, SystemNotification>()
    private val oneAtATime = Mutex()

    /** Listens from the first notification on. Before that there is nothing to click. */
    private val listening by lazy {
        bus.onNotifications(onClick = { id -> shown[id]?.let { onClick(it.target) } }, onClosed = { shown.remove(it) })
    }

    override suspend fun post(notification: SystemNotification) = onBus {
        listening
        val old = idsOf { it.kind == notification.kind && it.key == notification.key }.firstOrNull()
        val id = bus.notify(BusNotification(replaces = old, title = notification.title, text = notification.text))
        if (old != null) shown.remove(old)
        shown[id] = notification
    }

    override suspend fun cancel(kind: NotificationKind) = close { it.kind == kind }

    override suspend fun cancelAll() = close { true }

    private suspend fun close(which: (SystemNotification) -> Boolean) = onBus {
        idsOf(which).forEach { id ->
            shown.remove(id)
            try {
                bus.closeNotification(id)
            } catch (e: DBusExecutionException) {
                // The user may just have closed it, and the others are still to go.
                log.i(e) { "The desktop didn't take a notification back." }
            }
        }
    }

    private fun idsOf(which: (SystemNotification) -> Boolean): List<Long> = shown.filterValues(which).keys.toList()

    /** Runs [call] after the ones before it. What the desktop doesn't take is dropped. */
    private suspend fun onBus(call: () -> Unit) = oneAtATime.withLock {
        withContext(dispatchers.io) { runSuspendCatching { call() } }
            .onFailure { log.w(it) { "The desktop didn't show a notification." } }
        Unit
    }
}

private val log = Logger.withTag("DesktopNotifier")
