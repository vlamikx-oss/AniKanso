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
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasParent
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.v2.runComposeUiTest
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.designsystem.theme.ColorSource
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.ScoreFormat
import dev.vlamikx.anikanso.core.ui.KeyboardShortcutRoot
import dev.vlamikx.anikanso.feature.profile.domain.StatsGenre
import dev.vlamikx.anikanso.feature.profile.domain.StatsGroup
import dev.vlamikx.anikanso.feature.profile.domain.StatsList
import dev.vlamikx.anikanso.feature.profile.domain.StatsPerson
import dev.vlamikx.anikanso.feature.profile.domain.StatsSort
import dev.vlamikx.anikanso.feature.profile.domain.StatsStudio
import dev.vlamikx.anikanso.feature.profile.domain.StatsTag
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The list tabs of the Stats. On the JVM it runs with the desktop renderer, offscreen. */
@OptIn(ExperimentalTestApi::class)
class StatsListTabTest {

    private val events = mutableListOf<StatsEvent>()

    private val overview = testOverview.copy(
        testStats.anime.copy(
            genres = listOf(
                StatsGroup("Drama", titles = 12, meanScore = 82.3, amount = 4_560),
                StatsGroup("Comedy", titles = 5, meanScore = 91.0, amount = 45),
                StatsGroup("Mecha", titles = 1, meanScore = 0.0, amount = 0),
            ),
            tags = listOf(group(StatsTag(1, "Food", isAdult = false))),
            staff = listOf(group(StatsPerson(2, "Someone", image = null))),
            voiceActors = listOf(group(StatsPerson(3, "Speaker", image = null))),
            studios = listOf(group(StatsStudio(4, "Studio"))),
        ),
    )
    private val genres = StatsState.Viewer(MediaType.ANIME, overview = overview, list = StatsList.GENRES)

    @Test
    fun theTypesListsFollowTheOverviewInTheTabs() {
        val cases = mapOf(
            MediaType.ANIME to listOf("Overview", "Genres", "Tags", "Staff", "Voice actors", "Studios"),
            MediaType.MANGA to listOf("Overview", "Genres", "Tags", "Staff"),
        )
        for ((type, names) in cases) {
            events.clear()
            runComposeUiTest {
                show(StatsState.Viewer(type))

                val tabs = onAllNodes(isSelectable())
                names.forEachIndexed { index, name ->
                    tabs[index].assertTextEquals(name).performScrollTo().performClick()
                }
                tabs[0].assertIsSelected()
                assertEquals(names.size, tabs.fetchSemanticsNodes().size)
            }
            assertEquals((listOf(null) + StatsList.of(type)).map { StatsEvent.TabPicked(it) }, events.toList())
        }
    }

    @Test
    fun aRowHasItsPlaceItsNameAndItsFigures() = runComposeUiTest {
        show(genres)

        onNodeWithText("Your top 30 by titles").assertIsDisplayed()
        val rows = onAllNodes(isRow)
        rows[0].assertTextEquals("#1", "Drama", "12 titles\u00A0· Mean score: 8.2\u00A0· 3d 4h")
        rows[1].assertTextEquals("#2", "Comedy", "5 titles\u00A0· Mean score: 9.1\u00A0· 45m")
        // Nobody has scored or watched it yet.
        rows[2].assertTextEquals("#3", "Mecha", "1 title")
    }

    @Test
    fun mangaIsCountedInChapters() = runComposeUiTest {
        val stats = testStats.manga.copy(genres = listOf(StatsGroup("Drama", 7, meanScore = 80.0, amount = 1_200)))
        val stars = OverviewContent.Loaded(stats, ScoreFormat.POINT_5, ScoreFormat.POINT_5)
        show(StatsState.Viewer(MediaType.MANGA, overview = stars, list = StatsList.GENRES, sort = StatsSort.AMOUNT))

        onNodeWithText("Chapters").assertIsSelected()
        onNodeWithText("Your top 30 by chapters").assertIsDisplayed()
        onNode(isRow)
            .assertTextEquals("#1", "Drama", "7 titles\u00A0· Mean score: 4 of 5 stars\u00A0· 1,200 chapters")
    }

    @Test
    fun aChipSortsTheRowsUnderItsHeading() = runComposeUiTest {
        var state by mutableStateOf(genres)
        show { state }
        val cases = listOf(
            Triple("Mean score", "Your top 30 by mean score", listOf("Comedy", "Drama")),
            Triple("Time", "Your top 30 by time", listOf("Drama", "Comedy", "Mecha")),
            Triple("Titles", "Your top 30 by titles", listOf("Drama", "Comedy", "Mecha")),
        )
        for ((chip, heading, names) in cases) {
            onNodeWithText(chip).performClick()
            state = state.copy(sort = (events.last() as StatsEvent.SortPicked).sort)
            waitForIdle()

            onNodeWithText(chip).assertIsSelected()
            onNodeWithText(heading).assertIsDisplayed()
            // By where they are: the semantics keep the order in which the rows were first there.
            val rows = names.map { onNode(hasText(it)).fetchSemanticsNode().positionInRoot.y }
            assertEquals(rows.sorted(), rows, chip)
            assertEquals(names.size, onAllNodes(isRow).fetchSemanticsNodes().size, chip)
        }
    }

    @Test
    fun aRowOfEachListOpensWhatItIsOf() {
        val cases = mapOf(
            StatsList.GENRES to StatsGenre("Drama"),
            StatsList.TAGS to StatsTag(1, "Food", isAdult = false),
            StatsList.STAFF to StatsPerson(2, "Someone", image = null),
            StatsList.VOICE_ACTORS to StatsPerson(3, "Speaker", image = null),
            StatsList.STUDIOS to StatsStudio(4, "Studio"),
        )
        assertEquals(StatsList.entries.toSet(), cases.keys)
        for ((list, item) in cases) {
            runComposeUiTest {
                show(genres.copy(list = list))
                onNodeWithText(item.name).performClick()
            }
            assertEquals(StatsEvent.ItemClicked(item), events.last())
        }
    }

    @Test
    fun anEmptyListBesideTotalsSaysSo() = runComposeUiTest {
        show(genres.copy(overview = testOverview))

        onNodeWithText("Nothing to show yet").assertIsDisplayed()
        onNodeWithText("Your top 30 by titles").assertDoesNotExist()
    }

    @Test
    fun withoutScoresTheMeanScoreSaysSoAndKeepsTheChips() {
        val unscored = listOf(StatsGroup("Drama", titles = 9, meanScore = 0.0, amount = 48))
        val cases = mapOf(MediaType.ANIME to testStats.anime, MediaType.MANGA to testStats.manga)
        for ((type, stats) in cases) {
            for (format in ScoreFormat.entries) {
                val overview = OverviewContent.Loaded(stats.copy(genres = unscored), format, format)
                runComposeUiTest {
                    show(genres.copy(type = type, overview = overview, sort = StatsSort.MEAN_SCORE))

                    onNodeWithText("Nothing is scored yet").assertIsDisplayed()
                    onNodeWithText("Your top 30 by mean score").assertDoesNotExist()
                    onNode(isRow).assertDoesNotExist()
                    onNodeWithText("Titles").performClick()
                }
                assertEquals(StatsEvent.SortPicked(StatsSort.TITLES), events.last(), "$type, $format")
            }
        }
    }

    @Test
    fun theKeyboardAloneSortsAndOpensARow() = runComposeUiTest {
        show(genres)

        // Back, the tabs, and then the chips.
        repeat(1 + 6 + 2) { press(Key.Tab) }
        press(Key.Enter)
        press(Key.Tab)
        press(Key.Tab)
        press(Key.Enter)

        assertEquals(
            listOf(StatsEvent.SortPicked(StatsSort.MEAN_SCORE), StatsEvent.ItemClicked(StatsGenre("Drama"))),
            events.toList(),
        )
    }

    @Test
    fun pullingAListDownRefreshes() = runComposeUiTest {
        show(genres)

        onNodeWithTag("profile-stats-screen").performTouchInput { swipeDown(startY = centerY) }
        waitForIdle()

        assertTrue(StatsEvent.Refresh in events)
    }

    /** What a click opens, on the card of a row. */
    private val isRow = hasClickAction() and hasParent(hasTestTag("profile-stats-item"))

    private fun ComposeUiTest.press(key: Key) {
        onAllNodes(isRoot()).onFirst().performKeyInput { pressKey(key) }
        waitForIdle()
    }

    private fun ComposeUiTest.show(state: StatsState) = show { state }

    private fun ComposeUiTest.show(state: () -> StatsState) = setContent {
        AniKansoTheme(colorSource = ColorSource.Vermilion) {
            KeyboardShortcutRoot(actions = emptyMap()) {
                StatsScreen(state = state(), onEvent = { events += it })
            }
        }
    }

    private fun <Key> group(key: Key) = StatsGroup(key, titles = 2, meanScore = 80.0, amount = 60)
}
