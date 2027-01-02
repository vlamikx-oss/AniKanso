// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.app.shared

import org.freedesktop.dbus.bin.EmbeddedDBusDaemon
import org.freedesktop.dbus.connections.impl.DBusConnection
import org.freedesktop.dbus.connections.impl.DBusConnectionBuilder
import org.freedesktop.dbus.types.UInt32
import org.freedesktop.dbus.types.Variant
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import kotlin.io.path.ExperimentalPathApi
import kotlin.io.path.createTempDirectory
import kotlin.io.path.deleteRecursively
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** What [DBusSessionBus] really sends and receives, on a bus that this process runs, and a desktop that records. */
@OptIn(ExperimentalPathApi::class)
class DBusSessionBusTest {

    private val folder = createTempDirectory("anikanso-bus")
    private val address = "unix:path=${folder.resolve("bus")}"
    private val daemon = EmbeddedDBusDaemon("$address,listen=true")
    private val connections = mutableListOf<DBusConnection>()

    @BeforeTest
    fun startBus() = daemon.startInBackgroundAndWait(WAIT_MILLIS)

    @AfterTest
    fun stopBus() {
        connections.forEach { it.disconnect() }
        daemon.close()
        folder.deleteRecursively()
    }

    @Test
    fun `one process has a name, until it ends`() {
        val first = connect()

        assertTrue(DBusSessionBus(first).takeName(NAME))
        assertFalse(DBusSessionBus(connect()).takeName(NAME))

        first.disconnect()
        assertTrue(DBusSessionBus(connect()).takeName(NAME))
    }

    @Test
    fun `Activate reaches the process that has the name, until that is closing`() {
        val first = DBusSessionBus(connect())
        val second = DBusSessionBus(connect())
        val activated = LinkedBlockingQueue<Unit>()
        first.answerActivate(NAME) { activated.add(Unit) }
        first.takeName(NAME)

        assertTrue(second.activate(NAME))
        assertNotNull(activated.poll(WAIT_MILLIS, TimeUnit.MILLISECONDS))

        first.stopAnswering(NAME)
        assertFalse(second.activate(NAME))
    }

    @Test
    fun `a notification has the launcher entry and a default action`() {
        val desktop = desktop("actions", "body")

        val id = DBusSessionBus(connect()).notify(BusNotification(replaces = 3, "Cats & Dogs", "Episode 5 aired"))

        assertEquals(41, id)
        assertEquals(
            listOf(
                "AniKanso",
                3L,
                "",
                "Cats & Dogs",
                "Episode 5 aired",
                listOf("default", ""),
                "anikanso-AniKanso",
                -1,
            ),
            desktop.posted.single(),
        )
    }

    @Test
    fun `a text is escaped where the desktop reads markup`() {
        val desktop = desktop("actions", "body", "body-markup")

        DBusSessionBus(connect()).notify(BusNotification(replaces = null, "Cats & Dogs", "Cats & Dogs, <3"))

        assertEquals(listOf("Cats & Dogs", "Cats &amp; Dogs, &lt;3"), desktop.posted.single().slice(3..4))
    }

    @Test
    fun `a click and a close come in turn, and the close of one is asked for by its id`() {
        val connection = connect()
        val desktop = desktop()
        val events = LinkedBlockingQueue<String>()
        val bus = DBusSessionBus(connect())
        bus.onNotifications(onClick = { events.add("click $it") }, onClosed = { events.add("closed $it") })

        val path = desktop.objectPath
        connection.sendMessage(FreedesktopNotifications.ActionInvoked(path, UInt32(41), "other"))
        connection.sendMessage(FreedesktopNotifications.ActionInvoked(path, UInt32(41), "default"))
        // Its popup has expired, and it is still in the desktop's list.
        connection.sendMessage(FreedesktopNotifications.NotificationClosed(path, UInt32(40), UInt32(1)))
        connection.sendMessage(FreedesktopNotifications.NotificationClosed(path, UInt32(41), UInt32(2)))
        bus.closeNotification(41)

        assertEquals("click 41", events.poll(WAIT_MILLIS, TimeUnit.MILLISECONDS))
        assertEquals("closed 41", events.poll(WAIT_MILLIS, TimeUnit.MILLISECONDS))
        assertEquals(listOf(41L), desktop.closed)
    }

    /** The variable of the environment has a system property of the same name, which goes first. */
    @Test
    fun `an address without a bus gives none, whatever is wrong with it`() {
        val before = System.getProperty(ADDRESS)
        try {
            listOf("unix:path=${folder.resolve("none")}", "", "disabled:", "nonsense").forEach { wrong ->
                System.setProperty(ADDRESS, wrong)
                assertNull(openSessionBus(), "with the address \"$wrong\"")
            }
            System.setProperty(ADDRESS, address)
            assertNotNull(openSessionBus())
        } finally {
            if (before == null) System.clearProperty(ADDRESS) else System.setProperty(ADDRESS, before)
        }
    }

    private fun connect(): DBusConnection =
        DBusConnectionBuilder.forAddress(address).withShared(false).build().also(connections::add)

    private fun desktop(vararg capabilities: String) = RecordingNotifications(capabilities.toList()).also {
        val connection = connect()
        connection.requestBusName("org.freedesktop.Notifications")
        connection.exportObject(it)
    }
}

/** Keeps what it is asked for. Every notification gets the id 41. */
private class RecordingNotifications(private val capabilities: List<String>) : FreedesktopNotifications {
    val posted = mutableListOf<List<Any>>()
    val closed = mutableListOf<Long>()

    override fun getObjectPath() = "/org/freedesktop/Notifications"

    override fun capabilities() = capabilities

    override fun show(
        appName: String,
        replacesId: UInt32,
        appIcon: String,
        summary: String,
        body: String,
        actions: List<String>,
        hints: Map<String, Variant<*>>,
        expireTimeout: Int,
    ): UInt32 {
        val entry = hints.getValue("desktop-entry").value
        posted += listOf(appName, replacesId.toLong(), appIcon, summary, body, actions, entry, expireTimeout)
        return UInt32(41)
    }

    override fun closeNotification(id: UInt32) {
        closed += id.toLong()
    }
}

private const val NAME = "dev.vlamikx.anikanso.test"
private const val ADDRESS = "DBUS_SESSION_BUS_ADDRESS"
private const val WAIT_MILLIS = 10_000L
