// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.app.shared

import org.freedesktop.dbus.exceptions.DBusExecutionException

/** What the processes of a test have in common: who has which name, who answers for it, and what the desktop shows. */
internal class FakeDesktop {
    val owners = mutableMapOf<String, FakeSessionBus>()

    /** What shows now, by id. */
    val shown = linkedMapOf<Long, BusNotification>()
    private var lastId = 0L

    /** One process's connection. */
    fun connect() = FakeSessionBus(this)

    fun show(notification: BusNotification): Long {
        val id = notification.replaces ?: ++lastId
        shown[id] = notification
        return id
    }
}

/** A connection to a [FakeDesktop]. */
internal class FakeSessionBus(private val desktop: FakeDesktop) : SessionBus {
    private val answering = mutableMapOf<String, () -> Unit>()
    private var clicked: (Long) -> Unit = {}
    private var closed: (Long) -> Unit = {}

    /** Every call fails while it is true, as when the bus is gone. */
    var isBroken = false

    /** Whether the process never answers, as one that hangs. */
    var hangs = false

    /** Whether the process ends when it is asked to show its window, before it can answer. */
    var endsWhenAsked = false

    /** The process ends, and the bus frees its names. */
    fun end() {
        desktop.owners.values.removeAll { it === this }
    }

    /** The user clicks the notification with this [id], which the desktop then closes. */
    fun click(id: Long) {
        clicked(id)
        dismiss(id)
    }

    /** The user closes it. */
    fun dismiss(id: Long) {
        desktop.shown.remove(id)
        closed(id)
    }

    override fun takeName(name: String): Boolean = answer { desktop.owners.getOrPut(name) { this } === this }

    override fun answerActivate(name: String, onActivate: () -> Unit) = answer { answering[name] = onActivate }

    override fun stopAnswering(name: String) {
        answering.remove(name)
    }

    override fun activate(name: String): Boolean = answer {
        val owner = desktop.owners[name] ?: return@answer false
        if (owner.hangs) throw DBusExecutionException("No reply within specified time")
        if (owner.endsWhenAsked) {
            owner.end()
            throw DBusExecutionException("Message recipient disconnected from message bus without replying")
        }
        owner.answering[name]?.invoke() != null
    }

    override fun notify(notification: BusNotification): Long = answer { desktop.show(notification) }

    override fun closeNotification(id: Long) = answer {
        if (desktop.shown.remove(id) == null) throw DBusExecutionException("Nothing shows with the id $id")
        closed(id)
    }

    override fun onNotifications(onClick: (id: Long) -> Unit, onClosed: (id: Long) -> Unit) = answer {
        clicked = onClick
        closed = onClosed
    }

    private fun <T> answer(call: () -> T): T {
        if (isBroken) throw DBusExecutionException("The connection is closed")
        return call()
    }
}
