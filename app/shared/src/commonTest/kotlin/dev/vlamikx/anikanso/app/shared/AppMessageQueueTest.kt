// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.app.shared

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.snapshots.Snapshot
import dev.vlamikx.anikanso.core.model.SessionState
import dev.vlamikx.anikanso.core.resources.generated.resources.Res
import dev.vlamikx.anikanso.core.resources.generated.resources.log_in
import dev.vlamikx.anikanso.core.resources.generated.resources.navigate_back
import dev.vlamikx.anikanso.core.resources.generated.resources.refresh
import dev.vlamikx.anikanso.core.resources.generated.resources.retry
import dev.vlamikx.anikanso.core.ui.AppMessage
import dev.vlamikx.anikanso.core.ui.MessageAction
import dev.vlamikx.anikanso.core.ui.MessageText
import dev.vlamikx.anikanso.feature.auth.testing.FakeSession
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestResult
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.jetbrains.compose.resources.StringResource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeSource

/** Which messages show, for how long, and what ends them. The strings are any that the app has. */
class AppMessageQueueTest {

    private val session = FakeSession(SessionState.LoggedIn(7))
    private val queue = AppMessageQueue(session)
    private val host = SnackbarHostState()

    /** What became of each message, in turn. */
    private val ends = mutableListOf<String>()

    @Test
    fun messagesShowOneAfterAnotherInTheirOrder() = windowTest {
        post("a", Res.string.refresh)
        post("b", Res.string.navigate_back)

        assertEquals("Refresh", awaitShown())
        host.currentSnackbarData?.dismiss()
        assertEquals("Back", awaitShown("Refresh"))
        host.currentSnackbarData?.performAction()
        awaitNothing()

        assertEquals(listOf("a dismissed", "b picked"), ends)
    }

    @Test
    fun aMessageWithAnActionShowsLong() = windowTest {
        post("a", Res.string.refresh)
        awaitShown()
        assertEquals(SnackbarDuration.Long, host.currentSnackbarData?.visuals?.duration)
        assertEquals("Retry", host.currentSnackbarData?.visuals?.actionLabel)
        host.currentSnackbarData?.dismiss()
        awaitNothing()

        queue.post(AppMessage(MessageText.Plain(Res.string.refresh)))
        awaitShown()
        assertEquals(SnackbarDuration.Short, host.currentSnackbarData?.visuals?.duration)
    }

    @Test
    fun withoutAVisibleWindowAMessageIsDroppedAsDismissed() = runTest {
        post("a", Res.string.refresh)
        assertEquals(listOf("a dismissed"), ends)

        val window = launch { queue.showIn(host) }
        settle()

        assertNull(host.currentSnackbarData, "it isn't stored")
        window.cancel()
    }

    @Test
    fun aWindowThatGoesTakesItsMessagesWithIt() = runTest {
        val window = launch { queue.showIn(host) }
        testScheduler.runCurrent()
        post("a", Res.string.refresh)
        post("b", Res.string.navigate_back)
        awaitShown()

        window.cancel()
        settle()

        assertEquals(listOf("a dismissed", "b dismissed"), ends)
        assertNull(host.currentSnackbarData)
        post("c", Res.string.refresh)
        assertEquals("c dismissed", ends.last())
    }

    @Test
    fun aFailureThatIsPostedAgainTakesThePlaceOfTheFirst() = windowTest {
        post("a", Res.string.refresh)
        awaitShown()
        val old = host.currentSnackbarData

        post("b", Res.string.refresh, replaces = true)
        waitUntil { host.currentSnackbarData.let { it != null && it !== old } }
        host.currentSnackbarData?.performAction()
        awaitNothing()

        assertEquals(listOf("a dismissed", "b picked"), ends)
    }

    @Test
    fun otherMessagesWithTheSameTextAllShow() = windowTest {
        post("a", Res.string.refresh)
        post("b", Res.string.refresh)
        awaitShown()
        val first = host.currentSnackbarData
        first?.performAction()
        waitUntil { host.currentSnackbarData.let { it != null && it !== first } }
        host.currentSnackbarData?.performAction()
        awaitNothing()

        assertEquals(listOf("a picked", "b picked"), ends)
    }

    @Test
    fun afterALogoutTheActionDoesNothingAndTheMessagesGo() = windowTest {
        post("a", Res.string.refresh)
        post("b", Res.string.navigate_back)
        awaitShown()

        // Picked before the queue has seen the logout.
        session.state.value = SessionState.Guest
        host.currentSnackbarData?.performAction()
        awaitNothing()

        assertEquals(listOf("a dismissed", "b dismissed"), ends.sorted())
    }

    @Test
    fun aLapsedSessionIsStillTheirs() = windowTest {
        post("a", Res.string.refresh)
        awaitShown()

        session.state.value = SessionState.Lapsed(7)
        settle()
        host.currentSnackbarData?.performAction()
        awaitNothing()

        assertEquals(listOf("a picked"), ends)
    }

    @Test
    fun aGuestsMessageStaysThroughALogin() = windowTest {
        session.state.value = SessionState.Guest
        post("a", Res.string.refresh)
        awaitShown()

        session.state.value = SessionState.LoggedIn(7)
        settle()
        host.currentSnackbarData?.performAction()
        awaitNothing()

        assertEquals(listOf("a picked"), ends)
    }

    @Test
    fun aMessageGoesWithItsOwner() = windowTest {
        val screen = Job()
        post("a", Res.string.refresh, owner = screen)
        awaitShown()

        screen.cancel()
        awaitNothing()

        assertEquals(listOf("a dismissed"), ends)
        // The screen is gone already.
        post("b", Res.string.log_in, owner = screen)
        awaitNothing()
        assertEquals(listOf("a dismissed", "b dismissed"), ends)
    }

    private fun post(name: String, text: StringResource, owner: Job? = null, replaces: Boolean = false) = queue.post(
        AppMessage(
            text = MessageText.Plain(text),
            action = MessageAction(Res.string.retry) { ends += "$name picked" },
            owner = owner,
            replacesSameText = replaces,
            onDismiss = { ends += "$name dismissed" },
        ),
    )

    /** Runs [test] while a window shows the messages. */
    private fun windowTest(test: suspend TestScope.() -> Unit): TestResult = runTest {
        val window = launch { queue.showIn(host) }
        testScheduler.runCurrent()
        test()
        window.cancel()
    }

    /** The text of the message that shows, once it isn't [before] any more. */
    private suspend fun TestScope.awaitShown(before: String? = null): String? {
        waitUntil { host.currentSnackbarData.let { it != null && it.visuals.message != before } }
        return host.currentSnackbarData?.visuals?.message
    }

    private suspend fun TestScope.awaitNothing() = waitUntil { host.currentSnackbarData == null && ends.isNotEmpty() }
        .also { settle() }

    private suspend fun TestScope.settle() {
        testScheduler.runCurrent()
        delay(1.milliseconds)
    }

    /** The strings are read on another thread, in real time. */
    private suspend fun TestScope.waitUntil(condition: () -> Boolean) {
        val start = TimeSource.Monotonic.markNow()
        while (!condition()) {
            check(start.elapsedNow() < 10_000.milliseconds) { "It didn't happen. So far: $ends" }
            Snapshot.sendApplyNotifications()
            settle()
        }
    }
}
