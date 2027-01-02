// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.profile.presentation

import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.test.withKeyDown
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.designsystem.theme.ColorSource
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.ScoreFormat
import dev.vlamikx.anikanso.core.ui.KeyboardShortcutRoot
import dev.vlamikx.anikanso.core.ui.LoadFailure
import kotlinx.collections.immutable.toImmutableList
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Profile. On the JVM it runs with the desktop renderer, offscreen. */
@OptIn(ExperimentalTestApi::class)
class ProfileScreenTest {

    private val events = mutableListOf<ProfileEvent>()
    private val page = ProfileState.Viewer(viewer = testViewer, stats = testTotals)

    @Test
    fun eachValueSaysWhatItIs() = runComposeUiTest {
        show(page)

        onNodeWithText("Viewer").assertIsDisplayed()
        for (hint in listOf(
            "Titles: 23",
            "Days watched: 49.4",
            "Mean score: 8.0",
            "Titles: 10",
            "Chapters read: 2,395",
            "Mean score: 9.0",
        )) {
            onNodeWithContentDescription(hint).assertExists()
        }
    }

    @Test
    fun theBannerFillsAWideWindowAndTheRestStaysInTheMiddle() = runComposeUiTest {
        show(page, windowWidth = 1700.dp)

        val banner = onNodeWithTag(TestTags.BANNER).getUnclippedBoundsInRoot()
        val avatar = onNodeWithTag(TestTags.AVATAR).getUnclippedBoundsInRoot()
        val favourites = onNodeWithTag(TestTags.OPEN_FAVOURITES).getUnclippedBoundsInRoot()
        assertEquals(1700.dp, banner.width)
        // The pane of 840 dp, and the margin in it.
        assertEquals((1700.dp - 840.dp) / 2 + 16.dp, avatar.left - banner.left)
        assertEquals(avatar.left, favourites.left)
        assertEquals(840.dp - 16.dp * 2, favourites.width)
        // The buttons are in the window's corner, as in a top bar.
        val overflow = onNodeWithContentDescription("More options").getUnclippedBoundsInRoot()
        assertTrue(banner.right - overflow.right < 16.dp, "$overflow is not in the corner of $banner")
    }

    @Test
    fun aButtonBesideThePaneCanBeClicked() = runComposeUiTest {
        show(page)

        val overflow = onNodeWithContentDescription("More options")
        val pane = onNodeWithTag(TestTags.OPEN_FAVOURITES).getUnclippedBoundsInRoot()
        assertTrue(overflow.getUnclippedBoundsInRoot().left > pane.right)
        overflow.performClick()
        onNodeWithText("Open on AniList").assertIsDisplayed()
    }

    @Test
    fun theMeanFollowsTheScoreFormat() {
        val hints = mapOf(
            ScoreFormat.POINT_100 to "Mean score: 80",
            ScoreFormat.POINT_10 to "Mean score: 8",
            ScoreFormat.POINT_5 to "Mean score: 4 of 5 stars",
            ScoreFormat.POINT_3 to "Mean score: Liked",
        )
        for ((format, hint) in hints) {
            runComposeUiTest {
                show(page.copy(viewer = testViewer.copy(scoreFormat = format)))
                onAllNodesWithContentDescription(hint).onFirst().assertExists()
            }
        }
    }

    @Test
    fun aTypeWithNoTitlesSaysSoAndCannotBeTapped() = runComposeUiTest {
        show(page.copy(stats = testTotals.copy(manga = Totals(0, 0, 0.0))))

        onNodeWithText("No manga in your Library yet").assertExists().assertHasNoClickAction()
    }

    @Test
    fun aCardOpensTheStatsOfItsType() = runComposeUiTest {
        show(page)

        onNodeWithText("Anime").performClick()
        onNodeWithText("Manga").performClick()

        assertEquals(
            listOf<ProfileEvent>(
                ProfileEvent.StatsClicked(MediaType.ANIME),
                ProfileEvent.StatsClicked(MediaType.MANGA),
            ),
            events,
        )
    }

    @Test
    fun theKeyboardOpensTheStats() = runComposeUiTest {
        show(page)

        // After the gear and the overflow.
        repeat(3) { press(Key.Tab) }
        press(Key.Enter)

        assertEquals(listOf<ProfileEvent>(ProfileEvent.StatsClicked(MediaType.ANIME)), events)
    }

    @Test
    fun aLapsedViewerSeesTheBannerOverTheirData() = runComposeUiTest {
        show(page.copy(lapsed = true))

        onNodeWithText("AniList logged you out. Log in to sync your changes").assertExists()
        onNodeWithContentDescription("Days watched: 49.4").assertExists()
    }

    @Test
    fun theFavouritesRowIsThereWithAndWithoutCovers() = runComposeUiTest {
        show(page)
        onNodeWithText("Favourites").performScrollTo().performClick()
        assertEquals(listOf<ProfileEvent>(ProfileEvent.FavouritesClicked), events)
    }

    @Test
    fun theCoversOfTheFavouritesBelongToTheRow() = runComposeUiTest {
        show(page.copy(favourites = PreviewFavouriteAnime.toImmutableList()))
        val row = onNodeWithTag("profile-open-favourites").performScrollTo()
        assertTrue(row.getUnclippedBoundsInRoot().height > 104.dp)
        row.performTouchInput { click(bottomCenter - Offset(0f, 40f)) }
        assertEquals(listOf<ProfileEvent>(ProfileEvent.FavouritesClicked), events)
    }

    @Test
    fun theOverflowIsLeftOutWithoutAPageToOpen() = runComposeUiTest {
        show(page.copy(viewer = testViewer.copy(siteUrl = null)))

        onNodeWithContentDescription("Settings").assertIsDisplayed()
        onNodeWithContentDescription("More options").assertDoesNotExist()
    }

    @Test
    fun theKeyboardAloneReachesEveryAction() = runComposeUiTest {
        show(page.copy(stats = StatsContent.Failed(LoadFailure.Offline), lapsed = true))

        press(Key.Tab)
        press(Key.Enter)
        press(Key.Tab)
        press(Key.Enter)
        onNodeWithText("Open on AniList").assertIsDisplayed()
        press(Key.DirectionDown)
        press(Key.Enter)
        press(Key.Tab)
        press(Key.Enter)
        press(Key.Tab)
        press(Key.Enter)
        press(Key.Tab)
        press(Key.Enter)
        onRoot().performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.R) } }

        assertEquals(
            listOf(
                ProfileEvent.SettingsClicked,
                ProfileEvent.OpenOnAniListClicked,
                ProfileEvent.LogInClicked,
                ProfileEvent.Retry,
                ProfileEvent.FavouritesClicked,
                ProfileEvent.Refresh,
            ),
            events,
        )
    }

    @Test
    fun aGuestReachesTheSettingsAndTheLoginWithTheKeyboard() = runComposeUiTest {
        show(ProfileState.Guest)

        onNodeWithText("Your stats and favourites").assertIsDisplayed()
        press(Key.Tab)
        press(Key.Enter)
        press(Key.Tab)
        press(Key.Enter)

        assertEquals(listOf<ProfileEvent>(ProfileEvent.SettingsClicked, ProfileEvent.LogInClicked), events)
    }

    @Test
    fun pullingDownRefreshes() = runComposeUiTest {
        show(page)

        onNodeWithTag("profile-screen").performTouchInput { swipeDown(startY = centerY) }
        waitForIdle()

        assertTrue(ProfileEvent.Refresh in events)
    }

    private fun ComposeUiTest.press(key: Key) {
        // An open menu is a root of its own, on top of the screen's.
        onAllNodes(isRoot()).onLast().performKeyInput { pressKey(key) }
        waitForIdle()
    }

    private fun ComposeUiTest.show(state: ProfileState, windowWidth: Dp = Dp.Unspecified) = setContent {
        AniKansoTheme(colorSource = ColorSource.Vermilion) {
            // The app's root, which runs the shortcuts and moves the focus with the arrow keys.
            KeyboardShortcutRoot(actions = emptyMap()) {
                ProfileScreen(state, onEvent = { events += it }, Modifier.requiredWidth(windowWidth))
            }
        }
    }
}
