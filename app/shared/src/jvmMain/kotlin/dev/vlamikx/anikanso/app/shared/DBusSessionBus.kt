// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.app.shared

import co.touchlab.kermit.Logger
import dev.vlamikx.anikanso.core.common.runSuspendCatching
import org.freedesktop.dbus.annotations.DBusInterfaceName
import org.freedesktop.dbus.annotations.DBusMemberName
import org.freedesktop.dbus.connections.impl.DBusConnection
import org.freedesktop.dbus.connections.impl.DBusConnectionBuilder
import org.freedesktop.dbus.errors.ServiceUnknown
import org.freedesktop.dbus.errors.UnknownObject
import org.freedesktop.dbus.interfaces.DBus
import org.freedesktop.dbus.interfaces.DBusInterface
import org.freedesktop.dbus.messages.DBusSignal
import org.freedesktop.dbus.types.UInt32
import org.freedesktop.dbus.types.Variant

/**
 * The name of the launcher entry of the packages, without `.desktop`: jpackage makes it of the package's name and the
 * app's, which `DesktopPackaging.kt` sets. The desktop takes the icon and the name of a notification from it.
 */
internal const val LAUNCHER_ENTRY = "anikanso-AniKanso"

/** The session bus over dbus-java. */
internal class DBusSessionBus(private val connection: DBusConnection) : SessionBus {

    private val bus = connection.getRemoteObject(BUS, BUS_PATH, DBus::class.java)

    override fun takeName(name: String): Boolean {
        val reply = bus.RequestName(name, UInt32(DBus.DBUS_NAME_FLAG_DO_NOT_QUEUE.toLong())).toInt()
        return reply == DBus.DBUS_REQUEST_NAME_REPLY_PRIMARY_OWNER ||
            reply == DBus.DBUS_REQUEST_NAME_REPLY_ALREADY_OWNER
    }

    override fun answerActivate(name: String, onActivate: () -> Unit) {
        val path = objectPath(name)
        connection.exportObject(path, ActivatedApplication(path, onActivate))
    }

    override fun stopAnswering(name: String) = connection.unExportObject(objectPath(name))

    override fun activate(name: String): Boolean = try {
        connection.getRemoteObject(name, objectPath(name), FreedesktopApplication::class.java).activate(emptyMap())
        true
    } catch (_: UnknownObject) {
        false
    } catch (_: ServiceUnknown) {
        false
    }

    override fun notify(notification: BusNotification): Long {
        val desktop = notifications()
        // Where the text may hold markup, a title with an "&" or a "<" would be read as some.
        val text = if (BODY_MARKUP in desktop.capabilities()) notification.text.escaped() else notification.text
        return desktop.show(
            APP_NAME,
            UInt32(notification.replaces ?: 0),
            // The launcher entry has the icon.
            "",
            notification.title,
            text,
            // A click on the notification itself, which needs no label.
            listOf(DEFAULT_ACTION, ""),
            mapOf("desktop-entry" to Variant(LAUNCHER_ENTRY)),
            SHOWN_AS_LONG_AS_OTHERS,
        ).toLong()
    }

    override fun closeNotification(id: Long) = notifications().closeNotification(UInt32(id))

    override fun onNotifications(onClick: (id: Long) -> Unit, onClosed: (id: Long) -> Unit) {
        connection.addSigHandler(FreedesktopNotifications.ActionInvoked::class.java) { signal ->
            if (signal.action == DEFAULT_ACTION) onClick(signal.id.toLong())
        }
        connection.addSigHandler(FreedesktopNotifications.NotificationClosed::class.java) { signal ->
            if (signal.reason.toInt() != EXPIRED) onClosed(signal.id.toLong())
        }
    }

    private fun notifications() =
        connection.getRemoteObject(NOTIFICATIONS, NOTIFICATIONS_PATH, FreedesktopNotifications::class.java)
}

/**
 * Connects to the session bus, or gives null where there is none, as on a computer without a desktop session. dbus-java
 * throws many kinds of exceptions for an address it can't use.
 */
internal fun openSessionBus(): SessionBus? = runSuspendCatching {
    DBusSessionBus(
        DBusConnectionBuilder.forSessionBus()
            // Nothing else uses it.
            .withShared(false)
            // A single try. By default a bus that isn't there is waited for, with no window to see for 10 seconds.
            .transportConfig().withTimeout(0).back()
            .build(),
    )
}
    .onFailure { log.i(it) { "No session bus: no notifications, and no check for another instance." } }
    .getOrNull()

/** What a launcher, or a second instance, calls to show an app that runs. */
@DBusInterfaceName("org.freedesktop.Application")
internal interface FreedesktopApplication : DBusInterface {
    @DBusMemberName("Activate")
    fun activate(platformData: Map<String, Variant<*>>)
}

private class ActivatedApplication(private val path: String, private val onActivate: () -> Unit) :
    FreedesktopApplication {
    override fun getObjectPath(): String = path

    override fun activate(platformData: Map<String, Variant<*>>) = onActivate()
}

/** The desktop's notifications, as the Desktop Notifications Specification has them. */
@DBusInterfaceName(NOTIFICATIONS)
internal interface FreedesktopNotifications : DBusInterface {

    @DBusMemberName("GetCapabilities")
    fun capabilities(): List<String>

    @Suppress("LongParameterList") // They are the specification's.
    // Not called `notify`: dbus-java takes that for the method every Java object has, and sends nothing.
    @DBusMemberName("Notify")
    fun show(
        appName: String,
        replacesId: UInt32,
        appIcon: String,
        summary: String,
        body: String,
        actions: List<String>,
        hints: Map<String, Variant<*>>,
        expireTimeout: Int,
    ): UInt32

    @DBusMemberName("CloseNotification")
    fun closeNotification(id: UInt32)

    class ActionInvoked(path: String, val id: UInt32, val action: String) : DBusSignal(path, id, action)

    class NotificationClosed(path: String, val id: UInt32, val reason: UInt32) : DBusSignal(path, id, reason)
}

/** Where the app that has [name] is on its connection, by the convention of `org.freedesktop.Application`. */
private fun objectPath(name: String): String = "/" + name.replace('.', '/')

private fun String.escaped(): String = replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")

private const val BUS = "org.freedesktop.DBus"
private const val BUS_PATH = "/org/freedesktop/DBus"
private const val NOTIFICATIONS = "org.freedesktop.Notifications"
private const val NOTIFICATIONS_PATH = "/org/freedesktop/Notifications"

/** Shown where the desktop doesn't find the launcher entry, as for the `.tar.gz` without one. */
private const val APP_NAME = "AniKanso"

private const val DEFAULT_ACTION = "default"
private const val BODY_MARKUP = "body-markup"

/** The reason for a popup that went by itself. The notification may still be in the desktop's list. */
private const val EXPIRED = 1

/** Leaves it to the desktop how long it shows a notification. */
private const val SHOWN_AS_LONG_AS_OTHERS = -1

private val log = Logger.withTag("SessionBus")
