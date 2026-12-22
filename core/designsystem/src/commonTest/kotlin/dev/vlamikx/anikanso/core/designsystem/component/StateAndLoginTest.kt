// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.designsystem.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import dev.vlamikx.anikanso.core.designsystem.icon.AppIcons
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The state component, a list's failed end and the login prompts: their words, and what their buttons run. */
@OptIn(ExperimentalTestApi::class)
class StateAndLoginTest {

    private val clicked = mutableListOf<String>()

    @Test
    fun aStateShowsItsWordsAndRunsItsAction() = runComposeUiTest {
        setContent {
            StateMessage(
                icon = AppIcons.Library,
                title = "No anime yet",
                line = "Add one from Discover.",
                action = LabeledAction("Browse Discover") { clicked += "Discover" },
            )
        }

        onNodeWithText("No anime yet").assertIsDisplayed()
        onNodeWithText("Add one from Discover.").assertIsDisplayed()
        onNodeWithText("Browse Discover").performClick()

        assertEquals(listOf("Discover"), clicked)
    }

    @Test
    fun aStateIsCentredInItsSpace() = runComposeUiTest {
        setContent {
            Box(Modifier.requiredSize(400.dp).testTag(SPACE)) {
                StateMessage(AppIcons.Library, title = "No anime yet", modifier = Modifier.testTag(STATE))
            }
        }

        val space = onNodeWithTag(SPACE).getUnclippedBoundsInRoot()
        val title = onNodeWithText("No anime yet").getUnclippedBoundsInRoot()
        assertEquals(space, onNodeWithTag(STATE).getUnclippedBoundsInRoot())
        assertEquals((space.left + space.right).value, (title.left + title.right).value, absoluteTolerance = 1f)
        assertTrue(title.top > space.top + space.height / 2 && title.bottom < space.bottom - space.height / 4)
    }

    @Test
    fun aStateInAListIsAsTallAsItsWords() = runComposeUiTest {
        setContent {
            LazyColumn(Modifier.requiredSize(400.dp)) {
                item { StateMessage(AppIcons.Library, title = "No anime yet") }
                item { Text("After it") }
            }
        }

        onNodeWithText("After it").assertIsDisplayed()
    }

    @Test
    fun aFailedNextPageCanBeRetried() = runComposeUiTest {
        setContent { LoadMoreFailure(onRetry = { clicked += "Retry" }) }

        onNodeWithText("Couldn’t load more").assertIsDisplayed()
        onNodeWithText("Retry").performClick()

        assertEquals(listOf("Retry"), clicked)
    }

    @Test
    fun theLoginCardLogsInOrRunsItsSecondAction() = runComposeUiTest {
        setContent {
            LoginCard(
                title = "Your shows",
                line = "Log in to see them.",
                onLogIn = { clicked += "log in" },
                secondaryAction = LabeledAction("Browse Discover") { clicked += "Discover" },
            )
        }

        onNodeWithText("Your shows").assertIsDisplayed()
        onNodeWithText("Log in to see them.").assertIsDisplayed()
        onNodeWithText("Log in with AniList").performClick()
        onNodeWithText("Browse Discover").performClick()

        assertEquals(listOf("log in", "Discover"), clicked)
    }

    @Test
    fun theLoginCardHasOneButtonWithoutASecondAction() = runComposeUiTest {
        setContent { LoginCard(title = "Your Library", line = "Log in to see it.", onLogIn = {}) }

        assertEquals(1, buttonCount())
    }

    @Test
    fun theLapsedBannerLogsInAgain() = runComposeUiTest {
        setContent { LapsedBanner(onLogIn = { clicked += "log in" }) }

        onNodeWithText("AniList logged you out. Log in to sync your changes").assertIsDisplayed()
        onNodeWithText("Log in").performClick()

        assertEquals(listOf("log in"), clicked)
    }

    private fun ComposeUiTest.buttonCount(): Int = onAllNodes(hasClickAction()).fetchSemanticsNodes().size
}

private const val SPACE = "space"
private const val STATE = "state"
