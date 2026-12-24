// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.ui

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class WaitingChangesTest {

    private val picked = mutableListOf<String>()

    @Test
    fun aClickExplainsItAndSyncs() = runComposeUiTest {
        show(count = 3)

        onNodeWithContentDescription("3 changes waiting to sync").performClick()
        onNodeWithText("3 changes waiting to sync").assertIsDisplayed()
        onNodeWithText(LINE).assertIsDisplayed()
        onNodeWithText("Sync now").performClick()

        assertEquals(listOf("sync"), picked)
        onNodeWithText(LINE).assertDoesNotExist()
    }

    @Test
    fun aLapsedSessionLogsIn() = runComposeUiTest {
        show(count = 1, lapsed = true)

        onNodeWithContentDescription("1 change waiting to sync").performClick()
        onNodeWithText("Log in").performClick()

        assertEquals(listOf("log in"), picked)
    }

    @Test
    fun theKeyboardOpensIt() = runComposeUiTest {
        show(count = 3)

        for (key in listOf(Key.Tab, Key.Enter)) {
            onAllNodes(isRoot()).onFirst().performKeyInput { pressKey(key) }
            waitForIdle()
        }

        onNodeWithText(LINE).assertIsDisplayed()
    }

    @Test
    fun withNothingWaitingItIsNotThere() = runComposeUiTest {
        show(count = 0)

        onNodeWithText("0").assertDoesNotExist()
    }

    private fun ComposeUiTest.show(count: Int, lapsed: Boolean = false) = setContent {
        WaitingChanges(count, lapsed, onSyncNow = { picked += "sync" }, onLogIn = { picked += "log in" })
    }
}

private const val LINE = "These changes are saved on this device. AniKanso sends them when it can reach AniList."
