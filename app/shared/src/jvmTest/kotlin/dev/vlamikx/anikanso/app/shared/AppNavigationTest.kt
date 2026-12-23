// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.app.shared

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.test.withKeyDown
import dev.vlamikx.anikanso.core.common.AppDirs
import dev.vlamikx.anikanso.core.common.BuildInfo
import dev.zacsweers.metro.createGraphFactory
import java.nio.file.Path
import kotlin.io.path.ExperimentalPathApi
import kotlin.io.path.createTempDirectory
import kotlin.io.path.deleteRecursively
import kotlin.test.AfterTest
import kotlin.test.Test

/** The whole app on the Offline sample: its destinations, and the back stack each one keeps. */
@OptIn(ExperimentalTestApi::class)
class AppNavigationTest {

    private val folder: Path = createTempDirectory("anikanso-navigation")

    @AfterTest
    @OptIn(ExperimentalPathApi::class)
    fun deleteFolder() {
        folder.deleteRecursively()
    }

    @Test
    fun `the app opens on Home, and Settings stays open on Profile until back closes it`() = runComposeUiTest {
        val graph = createGraphFactory<SampleGraph.Factory>().create(
            AppDirs(data = folder.resolve("data"), config = folder.resolve("config"), cache = folder.resolve("cache")),
            BuildInfo(debug = false, offlineSample = true),
        )
        setContent { App(graph) }
        awaitScreen("home-screen")

        onNodeWithTag("app-profile").performClick()
        awaitScreen("profile-screen")
        onNodeWithContentDescription("Settings").performClick()
        awaitScreen("settings-screen")

        onNodeWithTag("app-library").performClick()
        awaitScreen("library-screen")
        onNodeWithTag("app-profile").performClick()
        awaitScreen("settings-screen")

        goBack()
        awaitScreen("profile-screen")
        goBack()
        awaitScreen("home-screen")
        graph.database.close()
    }

    private fun ComposeUiTest.goBack() = onRoot().performKeyInput {
        withKeyDown(Key.AltLeft) { pressKey(Key.DirectionLeft) }
    }

    /** Waits until [tag] is the only screen: the one before it is gone once the change has been animated. */
    private fun ComposeUiTest.awaitScreen(tag: String) = waitUntil(timeoutMillis = 10_000) {
        val shown = ScreenTags.filter { onAllNodesWithTag(it).fetchSemanticsNodes().isNotEmpty() }
        shown == listOf(tag)
    }
}

private val ScreenTags = listOf("home-screen", "library-screen", "discover-screen", "profile-screen", "settings-screen")
