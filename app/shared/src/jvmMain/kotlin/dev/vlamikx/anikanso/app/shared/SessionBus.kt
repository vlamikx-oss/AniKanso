// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.app.shared

/**
 * What the app does on the session bus, the D-Bus of everything that runs in the user's session (ADR-0071). One
 * connection does all of it. The calls wait for their answer, and throw when there is none.
 */
internal interface SessionBus {

    /** Takes [name], which a single process has at a time. Returns false when another process has it. */
    fun takeName(name: String): Boolean

    /** Runs [onActivate] whenever another process calls [activate] for [name], from a thread of the bus. */
    fun answerActivate(name: String, onActivate: () -> Unit)

    /** Lets [activate] fail from now on, although this process still has [name]. */
    fun stopAnswering(name: String)

    /** Asks the process that has [name] to show its window. Returns false when it is closing or already gone. */
    fun activate(name: String): Boolean

    /** Has the desktop show [notification]. Returns the id the desktop gave it. */
    fun notify(notification: BusNotification): Long

    /** Has the desktop take back the notification with this [id]. */
    fun closeNotification(id: Long)

    /**
     * Runs [onClick] for each notification that is clicked and [onClosed] for each that is gone, one after another and
     * from a thread of the bus. One whose popup went by itself isn't gone: the desktop may keep it in its list. They get the ids of other apps' notifications too, because some desktops tell everyone.
     */
    fun onNotifications(onClick: (id: Long) -> Unit, onClosed: (id: Long) -> Unit)
}

/** A notification as the desktop takes it. */
internal data class BusNotification(
    /** The id of the one that it takes the place of, or null. */
    val replaces: Long?,
    val title: String,
    /** Plain text. */
    val text: String,
)
