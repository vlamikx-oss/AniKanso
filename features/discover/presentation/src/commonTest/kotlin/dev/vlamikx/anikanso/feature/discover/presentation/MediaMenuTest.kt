// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.discover.presentation

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.rightClick
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.test.waitUntilExactlyOneExists
import androidx.compose.ui.test.withKeyDown
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.designsystem.theme.ColorSource
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.core.ui.KeyboardShortcutRoot
import dev.vlamikx.anikanso.feature.discover.domain.LandingRow
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlin.test.Test
import kotlin.test.assertEquals

/** The menu of a title in Discover, on the landing. Title 1 is in the Viewer's Library, and title 2 isn't. */
@OptIn(ExperimentalTestApi::class)
class MediaMenuTest {

    private val events = mutableListOf<DiscoverEvent>()
    private val viewer = ViewerLibrary(persistentMapOf(1 to MediaListStatus.CURRENT))

    @Test
    fun theKeyboardAloneOpensTheSheetOfATitle() = runComposeUiTest {
        show(viewer)
        onRoot().performKeyInput {
            repeat(TABS_TO_THE_ROW) { pressKey(Key.Tab) }
        }
        onNodeWithContentDescription("Title 1, Watching").assertIsFocused()

        onRoot().performKeyInput { withKeyDown(Key.ShiftLeft) { pressKey(Key.F10) } }
        waitUntilExactlyOneExists(hasText("Edit entry"))
        onNodeWithText("Add to Planning").assertDoesNotExist()
        onNodeWithText("Edit entry").performKeyInput {
            pressKey(Key.DirectionDown)
            pressKey(Key.Enter)
        }

        assertEquals(MediaMenuEvent.EditEntryClicked(mediaId = 1), events.last())
        onNodeWithText("Edit entry").assertDoesNotExist()
    }

    @Test
    fun theKeyboardAloneAddsATitleThatIsNotInTheLibrary() = runComposeUiTest {
        show(viewer)
        onRoot().performKeyInput {
            repeat(TABS_TO_THE_ROW) { pressKey(Key.Tab) }
            pressKey(Key.DirectionRight)
        }
        onNodeWithContentDescription("Title 2").assertIsFocused()

        onRoot().performKeyInput { withKeyDown(Key.ShiftLeft) { pressKey(Key.F10) } }
        waitUntilExactlyOneExists(hasText("Add to Planning"))
        onNodeWithText("Edit entry").performKeyInput {
            repeat(2) { pressKey(Key.DirectionDown) }
            pressKey(Key.Enter)
        }

        assertEquals(MediaMenuEvent.AddToPlanningClicked(mediaId = 2, title = "Title 2"), events.last())
    }

    @Test
    fun aLongPressOpensTheSheetAtOnceAndARightClickTheMenu() = runComposeUiTest {
        show(viewer)
        for (id in 1..2) {
            events.clear()
            onNodeWithContentDescription("Title $id", substring = true).performTouchInput { longClick() }
            onNodeWithText("Edit entry").assertDoesNotExist()
            assertEquals(listOf<DiscoverEvent>(MediaMenuEvent.EditEntryClicked(id)), events)
        }

        onNodeWithContentDescription("Title 2").performMouseInput { rightClick() }
        onNodeWithText("Edit entry").assertExists()
        onNodeWithText("Add to Planning").assertExists()
    }

    /** It may be in the Library on AniList, with a status that this would replace. */
    @Test
    fun noTitleIsAddedBeforeTheLibraryIsFetched() = runComposeUiTest {
        show(viewer.copy(isFetched = false))

        onNodeWithContentDescription("Title 2").performMouseInput { rightClick() }

        onNodeWithText("Edit entry").assertExists()
        onNodeWithText("Add to Planning").assertDoesNotExist()
    }

    /** A Guest only opens the details. */
    @Test
    fun aGuestHasNoStatusNoMenuAndNoPrompt() = runComposeUiTest {
        show(library = null)
        events.clear()

        val poster = onNodeWithContentDescription("Title 1")
        assertEquals(null, poster.fetchSemanticsNode().config.getOrNull(SemanticsActions.OnLongClick))
        poster.performMouseInput { rightClick() }
        poster.performClick()

        onNodeWithText("Watching").assertDoesNotExist()
        onNodeWithText("Edit entry").assertDoesNotExist()
        assertEquals(listOf<DiscoverEvent>(DiscoverEvent.MediaClicked(1)), events)
    }

    private fun ComposeUiTest.show(library: ViewerLibrary?) {
        val row = ShownRow(
            LandingRow.TRENDING_ANIME,
            RowContent.Loaded(persistentListOf(media(1), media(2)), TitleLanguage.ROMAJI),
        )
        setContent {
            AniKansoTheme(colorSource = ColorSource.Vermilion) {
                KeyboardShortcutRoot(actions = emptyMap()) {
                    DiscoverScreen(
                        DiscoverState(MediaType.ANIME, persistentListOf(row), library = library),
                        onEvent = { events += it },
                    )
                }
            }
        }
        waitForIdle()
    }

    private companion object {
        /** The search, the two halves of the switch, the header's button, and then the row's first item. */
        const val TABS_TO_THE_ROW = 5
    }
}
