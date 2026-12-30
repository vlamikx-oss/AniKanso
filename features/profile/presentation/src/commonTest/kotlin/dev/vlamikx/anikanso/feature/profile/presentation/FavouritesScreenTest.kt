// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.profile.presentation

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.test.withKeyDown
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.designsystem.theme.ColorSource
import dev.vlamikx.anikanso.core.model.FavouriteKind
import dev.vlamikx.anikanso.core.model.PersonCard
import dev.vlamikx.anikanso.core.model.PersonKind
import dev.vlamikx.anikanso.core.model.PersonName
import dev.vlamikx.anikanso.core.model.StaffNameLanguage
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.core.ui.KeyboardShortcutRoot
import dev.vlamikx.anikanso.core.ui.paging.ListEnd
import dev.vlamikx.anikanso.feature.profile.domain.Favourite
import kotlinx.collections.immutable.toImmutableList
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Favourites. On the JVM it runs with the desktop renderer, offscreen. */
@OptIn(ExperimentalTestApi::class)
class FavouritesScreenTest {

    private val events = mutableListOf<FavouritesEvent>()
    private var state by mutableStateOf<FavouritesState>(FavouritesState.Guest)

    @Test
    fun aTapOpensEachKindOfFavourite() = runComposeUiTest {
        show(FavouritesState.Viewer(content = titles(1)))
        onNodeWithText(PreviewFavouriteAnime[0].title.romaji!!).performClick()

        for (kind in PersonKind.entries) {
            state = FavouritesState.Viewer(tab = FavouriteKind.valueOf(kind.name), content = person(kind))
            waitForIdle()
            onNodeWithText("Someone").performClick()
        }

        assertEquals(
            listOf(FavouritesEvent.MediaClicked(0)) + PersonKind.entries.map { FavouritesEvent.PersonClicked(it, 5) },
            events,
        )
    }

    @Test
    fun anEmptyTabSaysHowToAddOne() = runComposeUiTest {
        val titles = mapOf(
            FavouriteKind.ANIME to "No favourite anime yet",
            FavouriteKind.MANGA to "No favourite manga yet",
            FavouriteKind.CHARACTER to "No favourite characters yet",
            FavouriteKind.STAFF to "No favourite staff yet",
            FavouriteKind.STUDIO to "No favourite studios yet",
        )
        show(FavouritesState.Guest)

        for ((kind, title) in titles) {
            state = FavouritesState.Viewer(tab = kind, content = FavouritesContent.Empty)
            waitForIdle()
            onNodeWithText(title).assertIsDisplayed()
            onNodeWithText("Tap the heart on a page to add one.").assertIsDisplayed()
        }
    }

    @Test
    fun aGuestGetsTheLoginCardWithoutTabs() = runComposeUiTest {
        show(FavouritesState.Guest)

        onNodeWithText("Your stats and favourites").assertIsDisplayed()
        onNodeWithText("Log in to see your anime and manga stats and favourites.").assertIsDisplayed()
        onNodeWithText("Characters").assertDoesNotExist()
        press(Key.Tab)
        press(Key.Enter)
        press(Key.Tab)
        press(Key.Enter)

        assertEquals(listOf<FavouritesEvent>(FavouritesEvent.BackClicked, FavouritesEvent.LogInClicked), events)
    }

    @Test
    fun aTabKeepsItsPlaceWhileAnotherOneIsOpen() = runComposeUiTest {
        val anime = FavouritesState.Viewer(content = titles(60))
        show(anime)
        onAllNodesWithTag(TestTags.FAVOURITE).onLast().assertExists()
        grid().performScrollToNode(hasText("Title 55"))

        state = FavouritesState.Viewer(tab = FavouriteKind.STUDIO, content = person(PersonKind.STUDIO))
        waitForIdle()
        onNodeWithText("Title 55").assertDoesNotExist()
        state = anime
        waitForIdle()

        onNodeWithText("Title 55").assertIsDisplayed()
    }

    @Test
    fun aListWhoseRestFailedOffersToRetry() = runComposeUiTest {
        show(FavouritesState.Viewer(content = titles(1).copy(end = ListEnd.LoadMoreFailed)))

        onNodeWithText("Retry").performClick()

        assertEquals(listOf<FavouritesEvent>(FavouritesEvent.Retry), events)
    }

    @Test
    fun theKeyboardAloneReachesEverything() = runComposeUiTest {
        show(FavouritesState.Viewer(lapsed = true, content = titles(2)))

        // Back, "Log in", the tabs and the first title.
        press(Key.Tab)
        press(Key.Enter)
        press(Key.Tab)
        press(Key.Enter)
        press(Key.Tab)
        press(Key.DirectionRight)
        press(Key.Enter)
        press(Key.DirectionDown)
        press(Key.Enter)
        onAllNodes(isRoot()).onLast().performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.R) } }

        assertEquals(FavouritesEvent.BackClicked, events[0])
        assertEquals(FavouritesEvent.LogInClicked, events[1])
        assertEquals(FavouritesEvent.TabPicked(FavouriteKind.MANGA), events[2])
        assertTrue(events[3] is FavouritesEvent.MediaClicked, "$events")
        assertEquals(FavouritesEvent.Refresh, events[4])
    }

    @Test
    fun theOpenTabIsSelectedAndPullingDownRefreshes() = runComposeUiTest {
        show(FavouritesState.Viewer(tab = FavouriteKind.STAFF, content = person(PersonKind.STAFF)))
        onNodeWithText("Staff").assertIsSelected()

        onNodeWithTag(TestTags.FAVOURITES_SCREEN).performTouchInput { swipeDown(startY = centerY) }
        waitForIdle()

        assertTrue(FavouritesEvent.Refresh in events)
    }

    private fun titles(count: Int) = loaded(
        List(count) { index ->
            val card = PreviewFavouriteAnime[index % PreviewFavouriteAnime.size]
            val title = if (count > PreviewFavouriteAnime.size) card.title.copy(romaji = "Title $index") else card.title
            Favourite.Media(card.copy(id = index, title = title))
        },
    )

    private fun person(kind: PersonKind) =
        loaded(listOf(Favourite.Person(PersonCard(kind, id = 5, PersonName(first = "Someone", full = "Someone")))))

    private fun loaded(items: List<Favourite>) = FavouritesContent.Loaded(
        items = items.toImmutableList(),
        end = ListEnd.Nothing,
        titleLanguage = TitleLanguage.ROMAJI,
        nameLanguage = StaffNameLanguage.ROMAJI,
    )

    private fun ComposeUiTest.grid() = onNode(hasScrollToNodeAction() and !hasText("Anime"))

    private fun ComposeUiTest.press(key: Key) {
        onAllNodes(isRoot()).onLast().performKeyInput { pressKey(key) }
        waitForIdle()
    }

    private fun ComposeUiTest.show(first: FavouritesState) {
        state = first
        setContent {
            AniKansoTheme(colorSource = ColorSource.Vermilion) {
                // The app's root, which runs the shortcuts and moves the focus with the arrow keys.
                KeyboardShortcutRoot(actions = emptyMap()) {
                    FavouritesScreen(state = state, onEvent = { events += it })
                }
            }
        }
    }
}
