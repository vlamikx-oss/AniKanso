// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.app.shared

import androidx.navigation3.runtime.NavKey
import dev.vlamikx.anikanso.core.testing.TestDispatcherProvider
import dev.vlamikx.anikanso.feature.home.api.HomeKey
import dev.vlamikx.anikanso.feature.media.api.MediaKey
import dev.vlamikx.anikanso.feature.notifications.api.NotificationKind
import dev.vlamikx.anikanso.feature.notifications.api.SystemNotification
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The desktop's notifications, on a fake bus (ADR-0071). */
class DesktopNotifierTest {

    private val desktop = FakeDesktop()
    private val bus = desktop.connect()
    private val opened = mutableListOf<NavKey>()

    @Test
    fun `it shows the title and the text`() = runTest {
        notifier().post(episode(1))

        assertEquals(listOf(BusNotification(replaces = null, "Title 1", "Episode 5 aired")), shown())
    }

    @Test
    fun `the same one again takes the place of the one that shows`() = runTest {
        val notifier = notifier()

        notifier.post(episode(1))
        notifier.post(episode(1).copy(text = "Episode 6 aired"))
        notifier.post(episode(1).copy(kind = NotificationKind.Inbox))

        assertEquals(listOf("Episode 6 aired", "Episode 5 aired"), shown().map { it.text })
    }

    @Test
    fun `the same one again is new once the user has closed it`() = runTest {
        val notifier = notifier()
        notifier.post(episode(1))
        bus.dismiss(desktop.shown.keys.single())

        notifier.post(episode(1))

        assertEquals(listOf<Long?>(null), shown().map { it.replaces })
    }

    @Test
    fun `a click opens its screen`() = runTest {
        val notifier = notifier()
        notifier.post(episode(1))
        notifier.post(episode(2).copy(target = HomeKey))

        desktop.shown.keys.toList().forEach(bus::click)

        assertEquals(listOf(MediaKey(1), HomeKey), opened)
    }

    @Test
    fun `a click on another app's notification opens nothing`() = runTest {
        val notifier = notifier()
        notifier.post(episode(1))
        val other = desktop.connect().notify(BusNotification(null, "Mail", "Hello"))

        bus.click(other)

        assertEquals(emptyList(), opened)
    }

    @Test
    fun `cancelAll takes back every one of this app, and no other`() = runTest {
        val notifier = notifier()
        notifier.post(episode(1))
        notifier.post(episode(2).copy(kind = NotificationKind.Inbox))
        desktop.connect().notify(BusNotification(null, "Mail", "Hello"))

        notifier.cancelAll()

        assertEquals(listOf("Mail"), shown().map { it.title })
    }

    @Test
    fun `cancelAll goes on after one that the desktop no longer knows`() = runTest {
        val notifier = notifier()
        notifier.post(episode(1))
        notifier.post(episode(2))
        desktop.shown.remove(desktop.shown.keys.first())

        notifier.cancelAll()

        assertEquals(emptyList(), shown())
    }

    @Test
    fun `cancel takes back one kind`() = runTest {
        val notifier = notifier()
        notifier.post(episode(1))
        notifier.post(episode(2).copy(kind = NotificationKind.Inbox))

        notifier.cancel(NotificationKind.Inbox)

        assertEquals(listOf("Title 1"), shown().map { it.title })
    }

    @Test
    fun `what the desktop doesn't take is dropped, and the next one shows`() = runTest {
        val notifier = notifier()
        bus.isBroken = true
        notifier.post(episode(1))
        notifier.cancelAll()
        bus.isBroken = false

        notifier.post(episode(2))
        bus.click(desktop.shown.keys.single())

        assertEquals(listOf<NavKey>(MediaKey(2)), opened)
    }

    @Test
    fun `with no instance on a bus nothing is posted`() = runTest {
        val dispatchers = TestDispatcherProvider(StandardTestDispatcher(testScheduler))

        assertEquals(SilentNotifier, PlatformNotifierBindings.provideSystemNotifier(null, dispatchers))
        val onBus = PlatformNotifierBindings.provideSystemNotifier(RunningInstance(bus, "name"), dispatchers)
        assertTrue(onBus is DesktopNotifier)
    }

    private fun shown(): List<BusNotification> = desktop.shown.values.toList()

    private fun TestScope.notifier() =
        DesktopNotifier(bus, TestDispatcherProvider(StandardTestDispatcher(testScheduler)), opened::add)

    private fun episode(mediaId: Int) = SystemNotification(
        kind = NotificationKind.Airing,
        key = "$mediaId/5",
        title = "Title $mediaId",
        text = "Episode 5 aired",
        cover = null,
        isAdult = false,
        target = MediaKey(mediaId),
    )
}
