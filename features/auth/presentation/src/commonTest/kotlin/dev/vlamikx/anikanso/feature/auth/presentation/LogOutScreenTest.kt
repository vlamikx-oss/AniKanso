// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.auth.presentation

import androidx.compose.runtime.Composable
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.designsystem.theme.ColorSource
import dev.vlamikx.anikanso.core.ui.KeyboardShortcutRoot
import dev.vlamikx.anikanso.core.ui.LoadFailure
import dev.vlamikx.anikanso.feature.auth.domain.OthersPendingEdits
import kotlin.test.Test
import kotlin.test.assertEquals

/** What the two dialogs of a logout and of someone else's login say and offer, with the keyboard alone. */
@OptIn(ExperimentalTestApi::class)
class LogOutScreenTest {

    private val events = mutableListOf<LogOutEvent>()

    @Test
    fun withNothingToLoseItIsAPlainQuestion() = runComposeUiTest {
        show(LogOutState(pendingEdits = 0))
        onNodeWithText("Log out?").assertIsDisplayed()
        onNodeWithText("Your Library stays on AniList; AniKanso deletes its copy on this device.").assertIsDisplayed()

        pressEachControl(count = 2)

        assertEquals(listOf(LogOutEvent.CancelClicked, LogOutEvent.LogOutClicked), events)
    }

    @Test
    fun othersPendingEditsGiveThreeChoices() = runComposeUiTest {
        show(LogOutState(pendingEdits = 3))
        onNodeWithText("3 changes haven’t synced yet").assertIsDisplayed()
        onNodeWithText("Send them to AniList first, or log out and lose them.").assertIsDisplayed()

        pressEachControl(count = 3)

        assertEquals(
            listOf(LogOutEvent.SyncAndLogOutClicked, LogOutEvent.LogOutClicked, LogOutEvent.CancelClicked),
            events,
        )
    }

    @Test
    fun aLapsedSessionOffersTheLoginInsteadOfTheSync() = runComposeUiTest {
        show(LogOutState(pendingEdits = 1, lapsed = true))
        onNodeWithText("1 change hasn’t synced yet").assertIsDisplayed()
        onNodeWithText("Send it to AniList first, or log out and lose it.").assertIsDisplayed()
        onNodeWithText("AniList logged you out. Log in to sync your changes.").assertIsDisplayed()
        onNodeWithText("Sync and log out").assertDoesNotExist()

        pressEachControl(count = 3)

        assertEquals(listOf(LogOutEvent.LogInClicked, LogOutEvent.LogOutClicked, LogOutEvent.CancelClicked), events)
    }

    @Test
    fun whileItSyncsTheUserCanStillLeaveOrLogOut() = runComposeUiTest {
        show(LogOutState(pendingEdits = 3, sending = true))

        onNodeWithText("Syncing…").assertIsNotEnabled()
        onNodeWithText("Log out anyway").assertIsEnabled()
        onNodeWithText("Cancel").assertIsEnabled()
    }

    @Test
    fun offlineSaysSo() = assertReason(LoadFailure.Offline, "You’re offline")

    @Test
    fun aniListNotAnsweringSaysSo() = assertReason(LoadFailure.NotAnswering, "AniList isn’t answering")

    @Test
    fun anythingElseSaysThatSomeWereNotSent() = assertReason(LoadFailure.Other, "Couldn’t send every change")

    @Test
    fun nothingShowsUntilItIsKnownWhatThereIsToLose() = runComposeUiTest {
        show(LogOutState())

        onNodeWithText("Log out?").assertDoesNotExist()
        onNodeWithText("Cancel").assertDoesNotExist()
    }

    @Test
    fun someoneElsesLoginSaysWhoseChangesItDeletes() = runComposeUiTest {
        val pressed = mutableListOf<String>()
        themed {
            DifferentViewerDialog(
                changes = OthersPendingEdits("kanso_reader", count = 3, "yuki_watches"),
                onLogIn = { pressed += "log in" },
                onCancel = { pressed += "cancel" },
            )
        }
        onNodeWithText("Log in as yuki_watches?").assertIsDisplayed()
        onNodeWithText("kanso_reader has 3 changes that haven’t synced. Logging in as yuki_watches deletes them.")
            .assertIsDisplayed()

        pressEachControl(count = 2)

        assertEquals(listOf("cancel", "log in"), pressed)
    }

    private fun assertReason(failure: LoadFailure, reason: String) = runComposeUiTest {
        show(LogOutState(pendingEdits = 3, failure = failure))

        onNodeWithText(reason).assertIsDisplayed()
        onNodeWithText("Sync and log out").assertIsEnabled()
    }

    /** Moves to the next [count] controls one by one and presses each. A dialog is the last root. */
    private fun ComposeUiTest.pressEachControl(count: Int) = onAllNodes(isRoot()).onLast().performKeyInput {
        repeat(count) {
            pressKey(Key.Tab)
            pressKey(Key.Enter)
        }
    }

    private fun ComposeUiTest.show(state: LogOutState) = themed { LogOutScreen(state, onEvent = { events += it }) }

    private fun ComposeUiTest.themed(content: @Composable () -> Unit) = setContent {
        AniKansoTheme(colorSource = ColorSource.Vermilion) {
            KeyboardShortcutRoot(actions = emptyMap(), content = content)
        }
    }
}
