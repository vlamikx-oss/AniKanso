// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.app.shared

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import dev.vlamikx.anikanso.core.ui.LoadFailure
import dev.vlamikx.anikanso.core.ui.syncFailedMessage
import dev.vlamikx.anikanso.feature.auth.testing.FakeSession
import kotlin.test.Test

/** When the app's window takes messages: as long as it is started, so not while it is minimised or in the background. */
@OptIn(ExperimentalTestApi::class)
class MessageHostTest {

    private val window = object : LifecycleOwner {
        override val lifecycle = LifecycleRegistry.createUnsafe(this)
    }

    @Test
    fun `only a visible window shows messages, and hiding it drops them`() = runComposeUiTest {
        val messages = AppMessageQueue(FakeSession())
        window.lifecycle.currentState = Lifecycle.State.CREATED
        setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides window) {
                Box(Modifier.fillMaxSize()) { MessageHost(messages) }
            }
        }

        messages.post(syncFailedMessage(LoadFailure.Offline) {})
        window.lifecycle.currentState = Lifecycle.State.STARTED
        waitForIdle()
        onNodeWithText(OFFLINE).assertDoesNotExist()

        messages.post(syncFailedMessage(LoadFailure.NotAnswering) {})
        waitUntil(timeoutMillis = 10_000) {
            onAllNodesWithText(NOT_ANSWERING).fetchSemanticsNodes().isNotEmpty()
        }
        onNodeWithText(NOT_ANSWERING).assertIsDisplayed()

        window.lifecycle.currentState = Lifecycle.State.CREATED
        waitForIdle()
        window.lifecycle.currentState = Lifecycle.State.STARTED
        waitForIdle()
        onNodeWithText(NOT_ANSWERING).assertDoesNotExist()
    }
}

private const val OFFLINE = "Couldn’t sync. You’re offline"
private const val NOT_ANSWERING = "Couldn’t sync. AniList isn’t answering"
