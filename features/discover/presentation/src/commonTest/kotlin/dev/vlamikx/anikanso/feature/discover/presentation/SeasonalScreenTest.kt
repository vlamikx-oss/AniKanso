// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.discover.presentation

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ComposeUiTestConfig
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.KeyInjectionScope
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.test.withKeyDown
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingSource
import androidx.paging.PagingState
import androidx.paging.compose.collectAsLazyPagingItems
import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.designsystem.theme.ColorSource
import dev.vlamikx.anikanso.core.model.ListLayout
import dev.vlamikx.anikanso.core.model.MediaFormat
import dev.vlamikx.anikanso.core.model.MediaSeason
import dev.vlamikx.anikanso.core.model.Season
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.core.ui.KeyboardShortcutRoot
import dev.vlamikx.anikanso.feature.discover.domain.RankedTitle
import dev.vlamikx.anikanso.feature.discover.domain.SeasonSort
import dev.vlamikx.anikanso.feature.discover.domain.SeasonalChart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The seasonal chart, on a list that Paging loads. On the JVM it runs with the desktop renderer, offscreen. */
@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class) // Compose's tests, and `setMain`.
class SeasonalScreenTest {

    private val events = mutableListOf<SeasonalEvent>()
    private val fall = SeasonalChart(Season(MediaSeason.FALL, 2026))

    /** What the first page has, and whether it fails when it's asked for. */
    private var found = (1..PAGE).map { RankedTitle(it, media(it)) }
    private var failing = false

    /** Null while there is no second page, else whether it fails when it's asked for. */
    private var nextPageFailing: Boolean? = null

    @Test
    fun theBarNamesTheSeasonAndItsArrowsStep() = runPagedUiTest {
        show(fall)

        onNodeWithContentDescription("Season: Fall 2026").assertIsDisplayed()
        onNodeWithContentDescription("Previous season").performClick()
        onNodeWithContentDescription("Next season").performClick()

        assertEquals(listOf<SeasonalEvent>(SeasonalEvent.PreviousClicked, SeasonalEvent.NextClicked), events)
    }

    @Test
    fun theArrowsStopAtTheOldestSeason() = runPagedUiTest {
        show(SeasonalChart(Season(MediaSeason.WINTER, 1940)))

        onNodeWithContentDescription("Previous season").assertIsNotEnabled()
        onNodeWithContentDescription("Next season").assertIsEnabled()
    }

    @Test
    fun theArrowsStopAtTheNewestSeason() = runPagedUiTest {
        show(SeasonalChart(Season(MediaSeason.FALL, 2027)))

        onNodeWithContentDescription("Previous season").assertIsEnabled()
        onNodeWithContentDescription("Next season").assertIsNotEnabled()
    }

    @Test
    fun theKeyboardKeepsItsPlaceAtTheOldestAndTheNewestSeason() {
        val ends = mapOf(
            Season(MediaSeason.SPRING, 1940) to ("Previous season" to "Season: Winter 1940"),
            Season(MediaSeason.SUMMER, 2027) to ("Next season" to "Season: Fall 2027"),
        )
        for ((season, end) in ends) {
            val (arrow, label) = end
            runPagedUiTest {
                show(SeasonalChart(season))
                onNodeWithContentDescription(arrow).requestFocus()
                press { pressKey(Key.Enter) }

                onNodeWithContentDescription(arrow).assertIsNotEnabled()
                onNodeWithContentDescription(label).assertIsFocused()
            }
        }
    }

    @Test
    fun theDialogPicksASeasonAndAYearTogether() = runPagedUiTest {
        show(fall)
        onNodeWithContentDescription("Season: Fall 2026").performClick()
        onNodeWithText("Fall").assertIsSelected()
        onNodeWithText("2026").assertIsSelected()

        onNodeWithText("Spring").performClick()
        onNode(hasScrollToIndexAction() and hasContentDescription("Year")).performScrollToNode(hasText("1940"))
        onNodeWithText("1940").performClick()
        assertEquals(emptyList(), events)
        onNodeWithText("OK").performClick()

        assertEquals(listOf<SeasonalEvent>(SeasonalEvent.SeasonPicked(Season(MediaSeason.SPRING, 1940))), events)
        onNodeWithTag("discover-season-dialog").assertDoesNotExist()
    }

    @Test
    fun theDialogEndsAtNextYearAndCancelPicksNothing() = runPagedUiTest {
        show(fall)
        onNodeWithContentDescription("Season: Fall 2026").performClick()
        onNodeWithText("2027").assertIsDisplayed()
        onNodeWithText("2028").assertDoesNotExist()

        onNodeWithText("Winter").performClick()
        onNodeWithText("Cancel").performClick()

        onNodeWithTag("discover-season-dialog").assertDoesNotExist()
        assertEquals(emptyList(), events)
    }

    @Test
    fun aTitleOpens() = runPagedUiTest {
        show(fall)

        onNodeWithText("Title 2").performClick()

        assertEquals(listOf<SeasonalEvent>(SeasonalEvent.MediaClicked(2)), events)
    }

    @Test
    fun aFormatIsTurnedOffAndOn() = runPagedUiTest {
        show(fall.copy(formats = fall.formats - MediaFormat.TV_SHORT))

        onNode(hasText("Movie") and isSelectable()).assertIsSelected().performClick()
        onNode(hasText("TV Short") and isSelectable()).assertIsNotSelected().performClick()

        assertEquals(
            listOf<SeasonalEvent>(
                SeasonalEvent.FormatToggled(MediaFormat.MOVIE),
                SeasonalEvent.FormatToggled(MediaFormat.TV_SHORT),
            ),
            events,
        )
    }

    @Test
    fun theLastFormatCannotBeTurnedOff() = runPagedUiTest {
        show(fall.copy(formats = setOf(MediaFormat.ONA)))

        onNode(hasText("ONA") and isSelectable()).assertIsSelected().assertIsNotEnabled()
        onNode(hasText("TV") and isSelectable()).assertIsNotSelected().assertIsEnabled()
    }

    @Test
    fun theSortOffersFourAndAppliesAtOnce() = runPagedUiTest {
        show(fall)

        onNodeWithContentDescription("Sort: Popularity").performScrollTo().performClick()
        for (word in listOf("Popularity", "Score", "Title A–Z")) {
            onNode(hasText(word) and isSelectable()).assertIsDisplayed()
        }
        onNodeWithText("Start date").performClick()

        assertEquals(listOf<SeasonalEvent>(SeasonalEvent.SortPicked(SeasonSort.START_DATE)), events)
    }

    @Test
    fun aSeasonWithoutAnimeSaysSo() = runPagedUiTest {
        found = emptyList()
        show(SeasonalChart(Season(MediaSeason.WINTER, 2027)))

        onNodeWithText("No anime for Winter 2027").assertIsDisplayed()
        onNodeWithText("There may be some in the formats that are off.").assertDoesNotExist()
    }

    @Test
    fun withFormatsOffItSaysThatTheyMayHaveSome() = runPagedUiTest {
        found = emptyList()
        show(fall.copy(formats = setOf(MediaFormat.OVA)))

        onNodeWithText("No anime for Fall 2026").assertIsDisplayed()
        onNodeWithText("There may be some in the formats that are off.").assertIsDisplayed()
    }

    @Test
    fun aSeasonThatCannotLoadSaysWhyAndRetries() = runPagedUiTest {
        failing = true
        show(fall)

        onNodeWithText("You’re offline").assertIsDisplayed()
        failing = false
        onNodeWithText("Retry").performClick()
        waitForIdle()

        onNodeWithText("Title 1").assertIsDisplayed()
    }

    @Test
    fun aNextPageThatCannotLoadIsRetriedAtTheEndOfTheList() = runPagedUiTest {
        nextPageFailing = true
        show(fall)

        onNode(hasScrollToIndexAction()).performScrollToNode(hasText("Couldn’t load more"))
        nextPageFailing = false
        onNodeWithText("Retry").performClick()
        waitForIdle()

        onNode(hasScrollToIndexAction()).performScrollToNode(hasText("Title ${PAGE + 1}"))
        onNodeWithText("Couldn’t load more").assertDoesNotExist()
    }

    @Test
    fun pullingDownRefreshes() = runPagedUiTest {
        show(fall)

        onNodeWithTag("discover-seasonal-screen").performTouchInput { swipeDown(startY = centerY) }
        waitForIdle()

        assertTrue(SeasonalEvent.Refresh in events)
    }

    /** Step back, jump to a season, turn a format off, walk into the titles, refresh and go back. */
    @Test
    fun theKeyboardAloneDoesAllOfIt() = runPagedUiTest {
        show(fall)

        // Past the back button.
        press { repeat(2) { pressKey(Key.Tab) } }
        press { pressKey(Key.Enter) }
        press { pressKey(Key.Tab) }
        press { pressKey(Key.Enter) }
        pressInDialog { pressKey(Key.Tab) }
        onNodeWithText("Winter").assertIsFocused()
        pressInDialog { pressKey(Key.DirectionDown) }
        pressInDialog { pressKey(Key.Enter) }
        pressInDialog { pressKey(Key.DirectionRight) }
        pressInDialog { pressKey(Key.DirectionDown) }
        pressInDialog { pressKey(Key.Enter) }
        // One Tab leaves the years, for "Cancel", and one more is at "OK".
        pressInDialog { pressKey(Key.Tab) }
        onNodeWithText("Cancel").assertIsFocused()
        pressInDialog { pressKey(Key.Tab) }
        pressInDialog { pressKey(Key.Enter) }
        onNodeWithContentDescription("Season: Summer 2026").assertIsFocused()
        press { repeat(2) { pressKey(Key.Tab) } }
        press { pressKey(Key.Spacebar) }
        // Past the other formats and the sort.
        press { repeat(7) { pressKey(Key.Tab) } }
        onNodeWithText("Title 1").assertIsFocused()
        press { withKeyDown(Key.CtrlLeft) { pressKey(Key.R) } }
        press { withKeyDown(Key.AltLeft) { pressKey(Key.DirectionLeft) } }

        val picked = events.filterIsInstance<SeasonalEvent.SeasonPicked>().single()
        assertEquals(MediaSeason.SPRING, picked.season.season)
        assertEquals(
            listOf(
                SeasonalEvent.PreviousClicked,
                picked,
                SeasonalEvent.FormatToggled(MediaFormat.TV),
                SeasonalEvent.Refresh,
                SeasonalEvent.BackClicked,
            ),
            events,
        )
    }

    /**
     * Paging gives the screen its items on the main dispatcher, which in the app is the thread that Compose runs on. Here
     * that is the test's own, so the two share a dispatcher, or the list would change while the test looks at it.
     */
    private fun runPagedUiTest(test: suspend ComposeUiTest.() -> Unit) {
        val dispatcher = StandardTestDispatcher()
        Dispatchers.setMain(dispatcher)
        try {
            runComposeUiTest(ComposeUiTestConfig(effectContext = dispatcher), test)
        } finally {
            Dispatchers.resetMain()
        }
    }

    private fun ComposeUiTest.press(keys: KeyInjectionScope.() -> Unit) {
        // The tooltip of a focused button is a root of its own, after the screen's.
        onAllNodes(isRoot()).onFirst().performKeyInput(keys)
        waitForIdle()
    }

    private fun ComposeUiTest.pressInDialog(keys: KeyInjectionScope.() -> Unit) {
        onNode(isDialog()).performKeyInput(keys)
        waitForIdle()
    }

    private fun ComposeUiTest.show(chart: SeasonalChart) {
        val titles = Pager(PagingConfig(pageSize = PAGE)) { Titles() }.flow
        var state by mutableStateOf(
            SeasonalState(chart, newestYear = 2027, ChartLook(ListLayout.Compact, TitleLanguage.ROMAJI)),
        )
        val onEvent = { event: SeasonalEvent ->
            events += event
            val season = when (event) {
                SeasonalEvent.PreviousClicked -> state.previous
                SeasonalEvent.NextClicked -> state.next
                else -> null
            }
            if (season != null) state = state.copy(chart = state.chart.copy(season = season))
        }
        setContent {
            AniKansoTheme(colorSource = ColorSource.Vermilion) {
                KeyboardShortcutRoot(actions = emptyMap()) {
                    SeasonalScreen(titles.collectAsLazyPagingItems(), state, onEvent)
                }
            }
        }
        waitForIdle()
    }

    private inner class Titles : PagingSource<Int, RankedTitle>() {
        override suspend fun load(params: LoadParams<Int>): LoadResult<Int, RankedTitle> = when {
            params.key == null ->
                if (failing) {
                    LoadResult.Error(AppError.Network())
                } else {
                    LoadResult.Page(found, prevKey = null, nextKey = if (nextPageFailing == null) null else 1)
                }

            nextPageFailing == true -> LoadResult.Error(AppError.Network())

            else -> LoadResult.Page(listOf(RankedTitle(PAGE + 1, media(PAGE + 1))), prevKey = null, nextKey = null)
        }

        override fun getRefreshKey(state: PagingState<Int, RankedTitle>): Int? = null
    }

    private companion object {
        /** More than fit in the window. */
        const val PAGE = 40
    }
}
