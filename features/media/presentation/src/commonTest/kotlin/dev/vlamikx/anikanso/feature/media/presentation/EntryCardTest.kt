// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.media.presentation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.test.waitUntilExactlyOneExists
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.designsystem.theme.ColorSource
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.ScoreFormat
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.core.testing.TestStart
import dev.vlamikx.anikanso.core.testing.TestTimeZone
import dev.vlamikx.anikanso.core.ui.KeyboardShortcutRoot
import dev.vlamikx.anikanso.core.ui.media.LibraryItem
import kotlin.test.Test
import kotlin.test.assertEquals

/** The card of the Library on Media details. */
@OptIn(ExperimentalTestApi::class)
class EntryCardTest {

    private val events = mutableListOf<MediaEvent>()

    private val item = LibraryItem(
        media = testMedia,
        status = MediaListStatus.CURRENT,
        progress = 5,
        scoreRaw = 85,
        scoreFormat = ScoreFormat.POINT_10_DECIMAL,
        titleLanguage = TitleLanguage.ENGLISH,
        airedEpisodes = 6,
    )

    @Test
    fun theCardSaysTheEntryInWordsAndOpensItsSheet() = runComposeUiTest {
        show(EntryContent.InLibrary(item))

        val card = onNode(hasText("Watching") and hasClickAction())
        val config = card.fetchSemanticsNode().config
        assertEquals(
            listOf("Your score: 8.5", "Episode 5 of 12"),
            config.getOrNull(SemanticsProperties.ContentDescription),
        )
        assertEquals("Edit entry", config[SemanticsActions.OnClick].label)

        card.performClick()
        assertEquals(listOf<MediaEvent>(MediaEvent.EditEntryClicked(testMedia.id)), events)
    }

    @Test
    fun theButtonCountsOneMoreAndNotTheCard() = runComposeUiTest {
        show(EntryContent.InLibrary(item))

        onNodeWithContentDescription("Watched episode 6").performClick()

        assertEquals(listOf<MediaEvent>(MediaEvent.PlusOneClicked), events)
    }

    @Test
    fun everyStatusButCompletedCountsOn() {
        for (status in MediaListStatus.entries) {
            runComposeUiTest {
                show(EntryContent.InLibrary(item.copy(status = status)))
                onNodeWithContentDescription("Watched episode 6").run {
                    if (status == MediaListStatus.COMPLETED) assertDoesNotExist() else assertIsEnabled()
                }
            }
        }
    }

    @Test
    fun onceNothingMoreIsOutItCountsNoFurther() = runComposeUiTest {
        show(EntryContent.InLibrary(item.copy(progress = 6)))

        onNodeWithContentDescription("Watched episode 7").assertIsNotEnabled()
        onNodeWithContentDescription("Caught up", substring = true).assertExists()
    }

    @Test
    fun anUnscoredEntryShowsNoScore() = runComposeUiTest {
        show(EntryContent.InLibrary(item.copy(scoreRaw = 0)))

        onNodeWithContentDescription("Your score", substring = true).assertDoesNotExist()
    }

    @Test
    fun aMangaHasItsOwnWords() = runComposeUiTest {
        val manga = testMedia.copy(type = MediaType.MANGA, episodes = null, chapters = 34)
        show(EntryContent.InLibrary(item.copy(media = manga)))

        onNodeWithText("Reading").assertExists()
        onNodeWithContentDescription("Read chapter 6").assertIsEnabled()
    }

    @Test
    fun theKeyboardAloneOpensTheSheetAndCountsOn() = runComposeUiTest {
        show(EntryContent.InLibrary(item))

        tabToTheCard()
        onNode(hasText("Watching") and hasClickAction()).assertIsFocused()
        press(Key.Enter)
        press(Key.Tab)
        press(Key.Enter)

        assertEquals(listOf(MediaEvent.EditEntryClicked(testMedia.id), MediaEvent.PlusOneClicked), events)
    }

    @Test
    fun theKeyboardAloneAddsATitleWithAnyStatus() = runComposeUiTest {
        show(EntryContent.NotInLibrary)

        tabToTheCard()
        onNodeWithText("Add to Planning").assertIsFocused()
        press(Key.Enter)
        press(Key.Tab)
        press(Key.Enter)
        waitUntilExactlyOneExists(hasText("Watching"))
        repeat(2) { press(Key.DirectionDown) }
        press(Key.Enter)

        val statuses = listOf(MediaListStatus.PLANNING, MediaListStatus.REPEATING)
        assertEquals<List<MediaEvent>>(statuses.map { MediaEvent.AddClicked(it) }, events)
        onNodeWithText("Watching").assertDoesNotExist()
    }

    @Test
    fun theMenuHasTheOtherFiveStatuses() = runComposeUiTest {
        show(EntryContent.NotInLibrary)

        onNodeWithContentDescription("Add with another status").performClick()

        for (word in listOf("Watching", "Rewatching", "Completed", "Paused", "Dropped")) {
            onNodeWithText(word).assertExists()
        }
        onNodeWithText("Planning").assertDoesNotExist()
    }

    @Test
    fun aGuestIsAskedToLogIn() = runComposeUiTest {
        show(EntryContent.Guest)

        onNodeWithText("Log in to track this").performClick()

        assertEquals(listOf<MediaEvent>(MediaEvent.LogInClicked), events)
    }

    @Test
    fun theCardFollowsWhatHappensToTheTitle() = runComposeUiTest {
        var entry by mutableStateOf<EntryContent?>(null)
        setContent { Page(entry) }
        onNodeWithTag("media-entry").assertDoesNotExist()

        entry = EntryContent.NotInLibrary
        onNodeWithText("Add to Planning").assertExists()

        entry = EntryContent.InLibrary(item.copy(progress = 11, airedEpisodes = null))
        onNodeWithText("Add to Planning").assertDoesNotExist()
        onNodeWithText("Watching").assertExists()

        entry = EntryContent.InLibrary(item.copy(status = MediaListStatus.COMPLETED, progress = 12))
        onNodeWithText("Completed").assertExists()
        onNodeWithText("Watching").assertDoesNotExist()
        onNodeWithContentDescription("Watched episode", substring = true).assertDoesNotExist()
    }

    /** The two buttons at the top and the title are before it: the page has no pictures here. */
    private fun ComposeUiTest.tabToTheCard() = repeat(4) { press(Key.Tab) }

    private fun ComposeUiTest.press(key: Key) {
        // An open menu is a root of its own, on top of the screen's.
        onAllNodes(isRoot()).onLast().performKeyInput { pressKey(key) }
        waitForIdle()
    }

    private fun ComposeUiTest.show(entry: EntryContent) = setContent { Page(entry) }

    @Composable
    private fun Page(entry: EntryContent?) {
        val page = MediaState.Page(
            media = testMedia,
            titleLanguage = TitleLanguage.ENGLISH,
            top = TopContent.Loaded(testTop),
            now = TestStart,
            timeZone = TestTimeZone,
            canEdit = true,
            entry = entry,
        )
        AniKansoTheme(colorSource = ColorSource.Vermilion) {
            KeyboardShortcutRoot(actions = emptyMap()) {
                MediaScreen(page, onEvent = { if (it != MediaEvent.LowerSectionsNear) events += it })
            }
        }
    }
}
