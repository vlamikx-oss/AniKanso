// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.discover.presentation

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ComposeUiTestConfig
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.rightClick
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
import dev.vlamikx.anikanso.core.model.Chart
import dev.vlamikx.anikanso.core.model.ListLayout
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.core.ui.KeyboardShortcutRoot
import dev.vlamikx.anikanso.feature.discover.domain.RankedTitle
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The screen of one Chart, on a list that Paging loads. On the JVM it runs with the desktop renderer, offscreen. */
@OptIn(ExperimentalTestApi::class, ExperimentalCoroutinesApi::class) // Compose's tests, and `setMain`.
class ChartScreenTest {

    private val events = mutableListOf<ChartEvent>()
    private val look = ChartLook(ListLayout.Compact, TitleLanguage.ROMAJI)

    /** The pages of the list, and those that fail when they are asked for. */
    private val pages = mutableListOf((1..PAGE).map { RankedTitle(it, media(it)) })
    private val failing = mutableSetOf<Int>()

    @Test
    fun onlyTheTop100NumbersItsTitles() = runPagedUiTest {
        show(ChartState(Chart.TOP_100_ANIME, look))

        onNodeWithText("Top 100 anime").assertIsDisplayed()
        onNodeWithText("#1").assertIsDisplayed()
    }

    @Test
    fun anotherChartDoesNot() = runPagedUiTest {
        show(ChartState(Chart.POPULAR_MANHWA, look))

        onNodeWithText("Popular manhwa").assertIsDisplayed()
        onNodeWithText("Title 1").assertIsDisplayed()
        onNodeWithText("#1").assertDoesNotExist()
    }

    @Test
    fun aTitleShowsItsStatusAndHasTheMenu() = runPagedUiTest {
        val library = ViewerLibrary(persistentMapOf(1 to MediaListStatus.DROPPED))
        show(ChartState(Chart.POPULAR_ANIME, look, library = library))
        events.clear()

        onNode(hasText("Title 1") and hasText("Dropped")).performMouseInput { rightClick() }
        onNodeWithText("Edit entry").performClick()

        assertEquals(listOf<ChartEvent>(MediaMenuEvent.EditEntryClicked(mediaId = 1)), events)
    }

    /** AniList can move a title to the next page between two requests. As the key of both, it would crash the list. */
    @Test
    fun aChartMayHoldATitleTwice() = runPagedUiTest {
        pages[0] = listOf(RankedTitle(1, media(1)), RankedTitle(2, media(1)))
        show(ChartState(Chart.TRENDING_ANIME, look))

        onAllNodesWithText("Title 1").assertCountEquals(2)
    }

    @Test
    fun nothingIsDrawnBeforeTheLayoutIsKnown() = runPagedUiTest {
        show(ChartState(Chart.TRENDING_ANIME))

        onAllNodesWithTag("discover-chart-title").assertCountEquals(0)
    }

    @Test
    fun aPageThatFailsSaysSoAtTheEndAndRetries() = runPagedUiTest {
        pages += listOf(RankedTitle(PAGE + 1, media(PAGE + 1)))
        failing += 1
        show(ChartState(Chart.TRENDING_ANIME, look))

        onNode(hasScrollToIndexAction()).performScrollToNode(hasText("Couldn’t load more"))
        failing.clear()
        onNodeWithText("Retry").performClick()
        waitForIdle()

        onNode(hasScrollToIndexAction()).performScrollToNode(hasText("Title ${PAGE + 1}"))
        onNodeWithText("Couldn’t load more").assertDoesNotExist()
        assertEquals(emptyList(), events)
    }

    @Test
    fun aChartThatCannotLoadSaysWhyAndRetries() = runPagedUiTest {
        failing += 0
        show(ChartState(Chart.TRENDING_ANIME, look))

        onNodeWithText("You’re offline").assertIsDisplayed()
        failing.clear()
        onNodeWithText("Retry").performClick()
        waitForIdle()

        onNodeWithText("Title 1").assertIsDisplayed()
    }

    @Test
    fun ctrlRRefreshesTheTitlesThatShow() = runPagedUiTest {
        show(ChartState(Chart.TRENDING_ANIME, look))

        pressCtrlR()

        assertEquals(listOf<ChartEvent>(ChartEvent.Refresh), events)
    }

    /** The screen says by itself how that goes, so no snackbar has to. */
    @Test
    fun withoutTitlesCtrlRLoadsThemInPlace() = runPagedUiTest {
        failing += 0
        show(ChartState(Chart.TRENDING_ANIME, look))
        failing.clear()

        pressCtrlR()

        onNodeWithText("Title 1").assertIsDisplayed()
        assertEquals(emptyList(), events)
    }

    @Test
    fun pullingDownRefreshes() = runPagedUiTest {
        show(ChartState(Chart.TRENDING_ANIME, look))

        onNodeWithTag("discover-chart-screen").performTouchInput { swipeDown(startY = centerY) }
        waitForIdle()

        assertTrue(ChartEvent.Refresh in events)
    }

    @Test
    fun aTitleOpens() = runPagedUiTest {
        show(ChartState(Chart.TRENDING_ANIME, look))

        onNodeWithText("Title 2").performClick()

        assertEquals(listOf<ChartEvent>(ChartEvent.MediaClicked(2)), events)
    }

    @Test
    fun theArrowGoesBack() = runPagedUiTest {
        show(ChartState(Chart.TRENDING_ANIME, look))

        onNodeWithContentDescription("Back").performClick()

        assertEquals(listOf<ChartEvent>(ChartEvent.BackClicked), events)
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

    private fun ComposeUiTest.pressCtrlR() {
        onRoot().performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.R) } }
        waitForIdle()
    }

    private fun ComposeUiTest.show(state: ChartState) {
        val titles = Pager(PagingConfig(pageSize = PAGE)) { Titles() }.flow
        setContent {
            AniKansoTheme(colorSource = ColorSource.Vermilion) {
                KeyboardShortcutRoot(actions = emptyMap()) {
                    ChartScreen(titles.collectAsLazyPagingItems(), state, onEvent = { events += it })
                }
            }
        }
        waitForIdle()
    }

    private inner class Titles : PagingSource<Int, RankedTitle>() {
        override suspend fun load(params: LoadParams<Int>): LoadResult<Int, RankedTitle> {
            val page = params.key ?: 0
            if (page in failing) return LoadResult.Error(AppError.Network())
            return LoadResult.Page(
                data = pages[page],
                prevKey = null,
                nextKey = (page + 1).takeIf { it < pages.size },
            )
        }

        override fun getRefreshKey(state: PagingState<Int, RankedTitle>): Int? = null
    }

    private companion object {
        /** More than fit in the window. */
        const val PAGE = 40
    }
}
