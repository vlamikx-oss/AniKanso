// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.media.presentation

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.designsystem.theme.ColorSource
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.feature.media.domain.ThemeSong
import kotlinx.collections.immutable.toImmutableList
import kotlin.test.Test
import kotlin.test.assertEquals

/** The openings and endings among the lower sections. */
@OptIn(ExperimentalTestApi::class)
class ThemeSongsTest {

    private val events = mutableListOf<MediaEvent>()

    @Test
    fun aSongSaysItsNumberTitlePerformersAndEpisodesAndOpensItsPage() = runComposeUiTest {
        val song = testSong("OP1")
        show(song)

        onNode(hasText("Openings and endings") and isHeading()).assertExists()
        // One element for a screen reader.
        onNode(
            hasClickAction() and hasText("OP1") and hasText("Song of OP1") and
                hasText("Band, Singer\u00A0· eps\u00A01–12"),
        ).performScrollTo().performClick()

        assertEquals(MediaEvent.LinkClicked(song.url), events.last())
    }

    @Test
    fun theyFollowTheRelationsBeforeTheStats() = runComposeUiTest {
        show(testSong("OP1"))

        val tops = listOf("Relations", "Openings and endings", "Stats")
            .map { onNode(hasText(it) and isHeading()).fetchSemanticsNode().positionInRoot.y }

        assertEquals(tops.sorted(), tops)
    }

    @Test
    fun theTitlesStartBelowEachOtherHoweverLongANumberIs() = runComposeUiTest {
        show(testSong("OP1"), testSong("ED1-TV"), testSong("ED1-EN4Kids"))

        val starts = listOf("OP1", "ED1-TV", "ED1-EN4Kids").map {
            onNodeWithText("Song of $it", useUnmergedTree = true).fetchSemanticsNode().positionInRoot.x
        }

        assertEquals(1, starts.distinct().size, "$starts")
    }

    @Test
    fun whatNobodyKnowsIsLeftOut() = runComposeUiTest {
        show(
            testSong("OP1").copy(episodes = "13", performers = emptyList()),
            testSong("OP2").copy(episodes = "2–", performers = listOf("Band")),
            testSong("ED1").copy(episodes = null),
            testSong("ED2").copy(title = null, episodes = null, performers = emptyList()),
        )

        for (text in listOf(
            "ep\u00A013",
            "Band\u00A0· eps\u00A02–",
            "Band, Singer",
            "ED2",
        )) {
            onNodeWithText(text).assertExists()
        }
    }

    @Test
    fun spoilersWaitUntilTheyAreAskedFor() = runComposeUiTest {
        show(testSong("OP1"), testSong("ED1", isSpoiler = true))
        onNodeWithText("Song of ED1").assertDoesNotExist()

        onNodeWithText("Show spoilers").performScrollTo().performClick()
        waitForIdle()
        onNodeWithText("Song of ED1").assertExists()

        onNodeWithText("Hide spoilers").performScrollTo().performClick()
        waitForIdle()
        onNodeWithText("Song of ED1").assertDoesNotExist()
        onNodeWithText("Song of OP1").assertExists()
    }

    @Test
    fun withoutASpoilerThereIsNothingToReveal() = runComposeUiTest {
        show(testSong("OP1"))

        onNodeWithText("Show spoilers").assertDoesNotExist()
    }

    @Test
    fun manySongsShowTheFirstSixAndUnfold() = runComposeUiTest {
        show(*Array(8) { testSong("OP${it + 1}") })
        onNodeWithText("Song of OP6").assertExists()
        onNodeWithText("Song of OP7").assertDoesNotExist()

        onNodeWithContentDescription("Show all openings and endings").performScrollTo().performClick()
        waitForIdle()
        onNodeWithText("Song of OP8").assertExists()

        onNodeWithContentDescription("Show fewer openings and endings").performScrollTo().performClick()
        waitForIdle()
        onNodeWithText("Song of OP8").assertDoesNotExist()
    }

    @Test
    fun withoutAnyThereIsNoCard() = runComposeUiTest {
        show()

        onNodeWithText("Openings and endings").assertDoesNotExist()
        onNodeWithText("Relations").assertExists()
    }

    @Test
    fun theKeyboardWalksFromOneToTheNextAndOpensIt() = runComposeUiTest {
        show(testSong("OP1"), testSong("ED1"))

        onNode(hasClickAction() and hasText("Song of OP1")).requestFocus()
        for (key in listOf(Key.Tab, Key.Enter)) onAllNodes(isRoot()).onLast().performKeyInput { pressKey(key) }

        assertEquals(MediaEvent.LinkClicked(testSong("ED1").url), events.last())
    }

    private fun ComposeUiTest.show(vararg songs: ThemeSong) {
        var unfolded by mutableStateOf(Unfolded())
        setContent {
            AniKansoTheme(colorSource = ColorSource.Vermilion) {
                val scroll = rememberScrollState()
                Column(Modifier.verticalScroll(scroll)) {
                    LowerSections(
                        content = LowerContent(testSections, themeSongs = songs.toList().toImmutableList()),
                        type = MediaType.ANIME,
                        scroll = scroll,
                        onEvent = {
                            events += it
                            if (it is MediaEvent.Unfold) unfolded = unfolded.after(it)
                        },
                        unfolded = unfolded,
                    )
                }
            }
        }
    }
}
