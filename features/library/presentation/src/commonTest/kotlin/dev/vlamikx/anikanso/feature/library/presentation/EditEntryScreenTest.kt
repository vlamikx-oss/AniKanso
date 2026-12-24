// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.presentation

import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.navigationevent.DirectNavigationEventInput
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import dev.vlamikx.anikanso.core.designsystem.component.ModalSheet
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.designsystem.theme.ColorSource
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.ScoreFormat
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.core.ui.LoadFailure
import kotlin.test.Test
import kotlin.test.assertEquals

/** The edit sheet, in the app's own sheet. On the JVM it runs with the desktop renderer, offscreen. */
@OptIn(ExperimentalTestApi::class)
class EditEntryScreenTest {

    private val events = mutableListOf<EditEntryEvent>()
    private var closed = 0
    private val escape = DirectNavigationEventInput()

    private val watching = EditEntryState.Title(
        media = libraryRow(id = 1, MediaListStatus.CURRENT).media,
        titleLanguage = TitleLanguage.ROMAJI,
        status = MediaListStatus.CURRENT,
        score = ScoreState(ScoreFormat.POINT_100, shown = 73.0),
    )

    @Test
    fun theKeyboardAlonePicksAStatusScoresRemovesAndCloses() = runComposeUiTest {
        show(watching)
        onNodeWithText("Title 1").assertIsDisplayed()
        onNodeWithText("TV\u00A0· 12 episodes").assertIsDisplayed()
        onNodeWithContentDescription("Watching").assertIsSelected()
        onNodeWithContentDescription("Completed").assertIsNotSelected()

        // Past the handle and the statuses before it.
        press(listOf(Key.Tab, Key.Tab, Key.Tab, Key.Tab, Key.Tab, Key.Enter))
        // Past the other statuses and the typed score to the slider, then past the ×.
        press(listOf(Key.Tab, Key.Tab, Key.Tab, Key.Tab, Key.DirectionRight))
        press(listOf(Key.Tab, Key.Tab, Key.Enter))
        assertEquals(
            listOf(
                EditEntryEvent.StatusPicked(MediaListStatus.COMPLETED),
                EditEntryEvent.ScorePicked(74.0),
                EditEntryEvent.RemoveClicked,
            ),
            events,
        )

        pressEscape()
        waitForIdle()
        assertEquals(1, closed)
    }

    @Test
    fun aTitleOutsideTheLibraryOffersTheStatusesOfItsType() = runComposeUiTest {
        show(watching.copy(media = watching.media.copy(type = MediaType.MANGA), status = null, score = null))
        onNodeWithText("Add to your Library").assertIsDisplayed()
        onNodeWithText("Remove").assertDoesNotExist()
        for (word in listOf("Reading", "Rereading", "Planning", "Completed", "Paused", "Dropped")) {
            onNodeWithText(word).assertIsDisplayed()
        }
    }

    @Test
    fun aFailureSaysWhyAndCanBeTriedAgain() = runComposeUiTest {
        show(EditEntryState.Failed(LoadFailure.Offline))
        onNodeWithText("Couldn’t load this title").assertIsDisplayed()
        onNodeWithText("You’re offline").assertIsDisplayed()
        onNodeWithText("Retry").assertIsDisplayed()
    }

    @Test
    fun aGuestIsAskedToLogIn() = runComposeUiTest {
        show(EditEntryState.Guest)
        onNodeWithText("Track this title").assertIsDisplayed()
        onNodeWithText("Log in to keep it in your Library and sync it with AniList.").assertIsDisplayed()
    }

    @Test
    fun aHiddenAdultTitleSaysWhereToTurnThemOn() = runComposeUiTest {
        show(EditEntryState.AdultHidden)
        onNodeWithText("Adult content is hidden").assertIsDisplayed()
        onNodeWithText("Turn it on in Settings").assertIsDisplayed()
        onNodeWithText("Title 1").assertDoesNotExist()
    }

    /** A window of the desktop app turns the key into this. The test's scene has no window. */
    private fun ComposeUiTest.pressEscape() = runOnIdle { escape.backCompleted() }

    /** The sheet's own window. A tooltip that shows is one too. */
    private fun ComposeUiTest.sheetRoot() = onNode(isRoot() and hasAnyDescendant(hasTestTag(TestTags.EDIT_ENTRY)))

    private fun ComposeUiTest.press(keys: List<Key>) = keys.forEach { key ->
        sheetRoot().performKeyInput { pressKey(key) }
        waitForIdle()
    }

    private fun ComposeUiTest.show(state: EditEntryState) {
        setContent {
            val dispatcher = LocalNavigationEventDispatcherOwner.current?.navigationEventDispatcher
            DisposableEffect(dispatcher) {
                dispatcher?.addInput(escape)
                onDispose { dispatcher?.removeInput(escape) }
            }
            AniKansoTheme(colorSource = ColorSource.Vermilion) {
                ModalSheet(onDismiss = { closed++ }) { EditEntryScreen(state, onEvent = { events += it }) }
            }
        }
        waitForIdle()
        onNodeWithTag(TestTags.EDIT_ENTRY).assertIsDisplayed()
    }
}
