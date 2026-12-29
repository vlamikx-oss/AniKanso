// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.profile.presentation

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.test.waitUntilExactlyOneExists
import androidx.compose.ui.test.withKeyDown
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.designsystem.theme.ColorSource
import dev.vlamikx.anikanso.core.model.MediaFormat
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.ScoreFormat
import dev.vlamikx.anikanso.core.ui.KeyboardShortcutRoot
import dev.vlamikx.anikanso.core.ui.LoadFailure
import dev.vlamikx.anikanso.feature.profile.domain.StatsGroup
import dev.vlamikx.anikanso.feature.profile.domain.inOverviewOrder
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The Stats of one type. On the JVM it runs with the desktop renderer, offscreen. */
@OptIn(ExperimentalTestApi::class)
class StatsScreenTest {

    private val events = mutableListOf<StatsEvent>()

    private val animeStats = testStats.anime.copy(
        standardDeviation = 14.1,
        episodesWatched = 2_919,
        scores = listOf(group(85, 2, meanScore = 85.0, amount = 4_560), group(90, 1, meanScore = 90.0, amount = 45)),
        lengths = listOf(group("1", 1, amount = 100), group("7-16", 2, amount = 300)),
        statuses = listOf(
            group(MediaListStatus.CURRENT, 3, amount = 1_500),
            group(MediaListStatus.PLANNING, 1, meanScore = 0.0, amount = 900),
        ),
        formats = listOf(group(MediaFormat.TV, 3), group(MediaFormat.MOVIE, 1)),
        countries = listOf(group("JP", 3), group("FR", 1)),
        releaseYears = listOf(group(2013, 1), group(2026, 2)),
        startYears = listOf(group(2026, 3)),
    ).inOverviewOrder()
    private val anime = OverviewContent.Loaded(animeStats, ScoreFormat.POINT_10_DECIMAL, ScoreFormat.POINT_10_DECIMAL)

    @Test
    fun theTilesSayWhatTheyAre() = runComposeUiTest {
        show(anime)

        onNodeWithText("Anime stats").assertIsDisplayed()
        onNodeWithText("Overview").assertIsSelected()
        for (hint in listOf(
            "Titles: 23",
            "Episodes watched: 2,919",
            "Days watched: 49.4",
            "Mean score: 8.0",
            "Standard deviation: 1.4",
        )) {
            onNodeWithContentDescription(hint).assertExists()
        }
    }

    @Test
    fun mangaCountsChaptersAndVolumes() = runComposeUiTest {
        val stats = testStats.manga.copy(
            volumesRead = 214,
            scores = listOf(group(100, 1, meanScore = 100.0, 1_200)),
            statuses = listOf(group(MediaListStatus.CURRENT, 1)),
            startYears = listOf(group(2026, 1, amount = 1)),
        )
        show(OverviewContent.Loaded(stats, ScoreFormat.POINT_100, ScoreFormat.POINT_100), MediaType.MANGA)

        onNodeWithText("Manga stats").assertIsDisplayed()
        onNodeWithContentDescription("Chapters read: 2,395").assertExists()
        onNodeWithContentDescription("Volumes read: 214").assertExists()
        onNodeWithContentDescription("Score: 100: 1 title\u00A0· 1,200 chapters\u00A0· Mean score: 100")
            .assertExists()
        onNodeWithContentDescription("Status: Reading: ", substring = true).assertExists()
        onNodeWithContentDescription("Read year: 2026: 1 title\u00A0· 1 chapter\u00A0· Mean score: 80").assertExists()
    }

    @Test
    fun nothingScoredHasNeitherAMeanNorADeviation() = runComposeUiTest {
        show(anime.copy(stats = testStats.anime.copy(meanScore = 0.0)))

        onNodeWithContentDescription("Titles: 23").assertExists()
        onNodeWithContentDescription("Mean score", substring = true).assertDoesNotExist()
        onNodeWithContentDescription("Standard deviation", substring = true).assertDoesNotExist()
        onNodeWithText("Score").assertDoesNotExist()
    }

    @Test
    fun aScreenReaderHearsEveryValueOfEachChart() = runComposeUiTest {
        show(anime)

        for (chart in listOf(
            "Score: 8.5: 2 titles\u00A0· 3d 4h\u00A0· Mean score: 8.5; " +
                "9: 1 title\u00A0· 45m\u00A0· Mean score: 9.0",
            "Length: 1 episode: 1 title\u00A0· 1h 40m\u00A0· Mean score: 8.0; " +
                "7–16 episodes: 2 titles\u00A0· 5h 0m\u00A0· Mean score: 8.0",
            // Nobody has watched a planned title yet.
            "Status: Watching: 3 titles\u00A0· 75%\u00A0· 1d 1h\u00A0· Mean score: 8.0; " +
                "Planning: 1 title\u00A0· 25%",
            "Format: TV: 3 titles\u00A0· 75%\u00A0· 1h 0m\u00A0· Mean score: 8.0; " +
                "Movie: 1 title\u00A0· 25%\u00A0· 1h 0m\u00A0· Mean score: 8.0",
            "Release year: 2013: 1 title\u00A0· 1h 0m\u00A0· Mean score: 8.0; " +
                "2026: 2 titles\u00A0· 1h 0m\u00A0· Mean score: 8.0",
            "Watch year: 2026: 3 titles\u00A0· 1h 0m\u00A0· Mean score: 8.0",
            "Country: Japan: 3 titles\u00A0· 75%\u00A0· 1h 0m\u00A0· Mean score: 8.0; " +
                "FR: 1 title\u00A0· 25%\u00A0· 1h 0m\u00A0· Mean score: 8.0",
        )) {
            onNodeWithContentDescription(chart).assertExists()
        }
    }

    @Test
    fun aTapAndAHoverShowTheValueOfABar() = runComposeUiTest {
        show(anime)

        val scores = onNodeWithContentDescription("Score: ", substring = true).performScrollTo()
        scores.performTouchInput { click(Offset(width * 0.25f, height / 2f)) }
        waitUntilExactlyOneExists(hasText("8.5: 2 titles\u00A0· 3d 4h\u00A0· Mean score: 8.5"))

        val statuses = onNodeWithContentDescription("Status: ", substring = true).performScrollTo()
        statuses.performTouchInput { click(Offset(width - 5f, 5f)) }
        waitUntilExactlyOneExists(hasText("Planning: 1 title\u00A0· 25%"))
        statuses.performMouseInput { moveTo(Offset(width * 0.25f, 5f)) }
        waitUntilExactlyOneExists(hasText("Watching: 3 titles\u00A0· 75%\u00A0· 1d 1h\u00A0· Mean score: 8.0"))
    }

    @Test
    fun theScoresFollowTheScoreFormat() {
        val cases = mapOf(
            ScoreFormat.POINT_5 to "Score: 4 stars: 2 titles\u00A0· 1h 0m\u00A0· Mean score: 4 of 5 stars",
            ScoreFormat.POINT_3 to "Score: Liked: 2 titles\u00A0· 1h 0m\u00A0· Mean score: Liked",
        )
        for ((format, chart) in cases) {
            val key = if (format == ScoreFormat.POINT_5) 4 else 3
            runComposeUiTest {
                show(OverviewContent.Loaded(animeStats.copy(scores = listOf(group(key, 2))), format, format))
                onNodeWithContentDescription(chart).assertExists()
            }
        }
    }

    @Test
    fun aTypeWithoutTitlesSaysSo() = runComposeUiTest {
        show(OverviewContent.Empty, MediaType.MANGA)

        onNodeWithText("No manga in your Library yet").assertIsDisplayed()
    }

    @Test
    fun theKeyboardAloneGoesThroughTheChartsAndRefreshes() = runComposeUiTest {
        show(anime)

        press(Key.Tab)
        press(Key.Enter)
        // The tab, and then the first chart.
        press(Key.Tab)
        press(Key.Tab)
        waitUntilExactlyOneExists(hasText("8.5: 2 titles\u00A0· 3d 4h\u00A0· Mean score: 8.5"))
        press(Key.DirectionRight)
        waitUntilExactlyOneExists(hasText("9: 1 title\u00A0· 45m\u00A0· Mean score: 9.0"))
        press(Key.Tab)
        waitUntilExactlyOneExists(hasText("1 episode: 1 title\u00A0· 1h 40m\u00A0· Mean score: 8.0"))
        onAllNodes(isRoot()).onFirst().performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.R) } }

        assertEquals(listOf(StatsEvent.BackClicked, StatsEvent.Refresh), events)
    }

    @Test
    fun theKeyboardAloneRetriesAndLogsInAgain() = runComposeUiTest {
        show(OverviewContent.Failed(LoadFailure.Offline), lapsed = true)

        press(Key.Tab)
        press(Key.Tab)
        press(Key.Enter)
        press(Key.Tab)
        press(Key.Tab)
        press(Key.Enter)

        assertEquals(listOf<StatsEvent>(StatsEvent.LogInClicked, StatsEvent.Retry), events)
    }

    @Test
    fun aGuestLogsInFromTheCard() = runComposeUiTest {
        show(StatsState.Guest(MediaType.ANIME))

        onNodeWithText("Your stats and favourites").assertIsDisplayed()
        onNodeWithText("Overview").assertDoesNotExist()
        press(Key.Tab)
        press(Key.Tab)
        press(Key.Enter)

        assertEquals(listOf<StatsEvent>(StatsEvent.LogInClicked), events)
    }

    @Test
    fun pullingDownRefreshes() = runComposeUiTest {
        show(anime)

        onNodeWithTag("profile-stats-screen").performTouchInput { swipeDown(startY = centerY) }
        waitForIdle()

        assertTrue(StatsEvent.Refresh in events)
    }

    private fun ComposeUiTest.press(key: Key) {
        onAllNodes(isRoot()).onFirst().performKeyInput { pressKey(key) }
        waitForIdle()
    }

    private fun ComposeUiTest.show(
        overview: OverviewContent,
        type: MediaType = MediaType.ANIME,
        lapsed: Boolean = false,
    ) = show(StatsState.Viewer(type, lapsed, overview))

    private fun ComposeUiTest.show(state: StatsState) = setContent {
        AniKansoTheme(colorSource = ColorSource.Vermilion) {
            KeyboardShortcutRoot(actions = emptyMap()) {
                StatsScreen(state = state, onEvent = { events += it })
            }
        }
    }

    private fun <Key> group(key: Key, titles: Int, meanScore: Double = 80.0, amount: Int = 60) =
        StatsGroup(key, titles, meanScore, amount)
}
