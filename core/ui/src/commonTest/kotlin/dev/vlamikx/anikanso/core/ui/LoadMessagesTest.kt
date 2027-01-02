// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasProgressBarRangeInfo
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** What a screen with nothing to show says: that it loads, or why it couldn't. */
@OptIn(ExperimentalTestApi::class)
class LoadMessagesTest {

    @Test
    fun theSpinnerStaysAndTheWaitCountsDownUnderIt() = runComposeUiTest {
        val countdown = MutableStateFlow<Duration?>(null)
        setContent {
            CompositionLocalProvider(LocalAniListCountdown provides countdown) { LoadingMessage() }
        }
        assertSpinnerWith(wait = null)

        countdown.value = 65.seconds
        assertSpinnerWith(wait = "AniList asked us to wait · 1:05")

        countdown.value = 9.seconds
        assertSpinnerWith(wait = "AniList asked us to wait · 0:09")

        countdown.value = null
        assertSpinnerWith(wait = null)
    }

    @Test
    fun offlineSaysSo() = assertFailure(LoadFailure.Offline, "You’re offline")

    @Test
    fun aniListNotAnsweringSaysItMayBeDown() =
        assertFailure(LoadFailure.NotAnswering, "AniList isn’t answering", "It may be down for a moment.")

    @Test
    fun anythingElseSaysItCouldNotLoad() = assertFailure(LoadFailure.Other, "Couldn’t load")

    @Test
    fun theNetworksReturnTriesAgainOnce() = runComposeUiTest {
        val online = MutableStateFlow(false)
        val retries = countRetries(online)
        waitForIdle()
        assertEquals(0, retries())

        online.value = true
        waitForIdle()
        assertEquals(1, retries())
    }

    /** Android may notice only after the request failed. */
    @Test
    fun soItDoesWhenTheNetworkWasFoundGoneOnlyLater() = runComposeUiTest {
        val online = MutableStateFlow(true)
        val retries = countRetries(online)
        waitForIdle()
        assertEquals(0, retries())

        online.value = false
        waitForIdle()
        online.value = true
        waitForIdle()

        assertEquals(1, retries())
    }

    @Test
    fun aMessageThatWasOutOfSightWhenTheNetworkReturnedCatchesUp() = runComposeUiTest {
        val online = MutableStateFlow(false)
        var inSight by mutableStateOf(true)
        var retries = 0
        setContent {
            val saved = rememberSaveableStateHolder()
            CompositionLocalProvider(LocalOnline provides online) {
                if (inSight) {
                    saved.SaveableStateProvider("page") { LoadFailureMessage(LoadFailure.Offline, { retries++ }) }
                }
            }
        }
        waitForIdle()

        inSight = false
        waitForIdle()
        online.value = true
        waitForIdle()
        assertEquals(0, retries)

        inSight = true
        waitForIdle()
        assertEquals(1, retries)
    }

    @Test
    fun theNetworksReturnDoesNothingForAnotherFailureOrWhereItMustNot() {
        for ((failure, retriesWhenOnline) in listOf(
            LoadFailure.NotAnswering to true,
            LoadFailure.Other to true,
            LoadFailure.Offline to false,
        )) {
            runComposeUiTest {
                val online = MutableStateFlow(false)
                val retries = countRetries(online, failure, retriesWhenOnline)
                waitForIdle()

                online.value = true
                waitForIdle()

                assertEquals(0, retries(), "$failure")
            }
        }
    }

    private fun ComposeUiTest.countRetries(
        online: Flow<Boolean>,
        failure: LoadFailure = LoadFailure.Offline,
        retriesWhenOnline: Boolean = true,
    ): () -> Int {
        var retries = 0
        setContent {
            CompositionLocalProvider(LocalOnline provides online) {
                LoadFailureMessage(failure, onRetry = { retries++ }, retriesWhenOnline = retriesWhenOnline)
            }
        }
        return { retries }
    }

    private fun ComposeUiTest.assertSpinnerWith(wait: String?) {
        waitForIdle()
        onNode(hasProgressBarRangeInfo(ProgressBarRangeInfo.Indeterminate)).assertIsDisplayed()
        val shown = onAllNodes(hasText("AniList asked us to wait", substring = true)).fetchSemanticsNodes()
        assertEquals(if (wait == null) 0 else 1, shown.size)
        if (wait != null) onNodeWithText(wait).assertIsDisplayed()
    }

    private fun assertFailure(failure: LoadFailure, vararg words: String) = runComposeUiTest {
        var retries = 0
        setContent { LoadFailureMessage(failure, onRetry = { retries++ }) }

        words.forEach { onNodeWithText(it).assertIsDisplayed() }
        onNodeWithText("Retry").performClick()

        assertEquals(1, retries)
    }
}
