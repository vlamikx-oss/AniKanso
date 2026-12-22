// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.designsystem.component

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.MouseInjectionScope
import androidx.compose.ui.test.TouchInjectionScope
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.longClick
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
import androidx.compose.ui.unit.dp
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.designsystem.theme.ColorSource
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import kotlin.test.Test
import kotlin.test.assertEquals

/** Moving a tile of a [ReorderableAdaptiveGrid] by its handle, its menu, the keyboard and a screen reader. */
@OptIn(ExperimentalTestApi::class)
class ReorderableAdaptiveGridTest {

    /** Every order the grid reported, oldest first. The grid shows the newest, as a screen's state would. */
    private val reported = mutableListOf<ImmutableList<String>>()
    private val gridState = LazyGridState()
    private var gridIsShown by mutableStateOf(true)

    @Test
    fun aFingerDragsATileByItsHandle() = runComposeUiTest {
        showGrid()

        onNodeWithText("A").performTouchInput { dragOnePlace(from = topRight + HANDLE_INSET) }
        waitForIdle()

        // Once, when the tile is dropped, not for each place it passes.
        assertEquals(listOf<List<String>>(listOf("B", "A", "C", "D", "E")), reported)
    }

    @Test
    fun aMouseDragsATileByItsHandle() = runComposeUiTest {
        showGrid()

        onNodeWithText("A").performMouseInput { dragOnePlace(from = topRight + HANDLE_INSET) }
        waitForIdle()

        assertEquals(listOf<List<String>>(listOf("B", "A", "C", "D", "E")), reported)
    }

    @Test
    fun aFingerThatRestsOnTheHandleStillDrags() = runComposeUiTest {
        showGrid()

        onNodeWithText("A").performTouchInput { dragOnePlace(from = topRight + HANDLE_INSET, rest = true) }
        waitForIdle()

        assertEquals(listOf<List<String>>(listOf("B", "A", "C", "D", "E")), reported)
        onNodeWithText("Move later").assertDoesNotExist()
    }

    @Test
    fun aMouseThatRestsOnTheHandleStillDrags() = runComposeUiTest {
        showGrid()

        onNodeWithText("A").performMouseInput { dragOnePlace(from = topRight + HANDLE_INSET, rest = true) }
        waitForIdle()

        assertEquals(listOf<List<String>>(listOf("B", "A", "C", "D", "E")), reported)
        onNodeWithText("Move later").assertDoesNotExist()
    }

    @Test
    fun aDragOutsideTheHandleMovesNothing() = runComposeUiTest {
        showGrid()

        onNodeWithText("A").performMouseInput { dragOnePlace(from = bottomLeft + Offset(4f, -4f)) }
        waitForIdle()

        assertEquals(emptyList(), reported)
    }

    @Test
    fun aQuickFlickOfATileThatIsPartlyScrolledAwayLeavesTheHandlesWorking() = runComposeUiTest {
        showGrid(('A'..'L').map { "$it" })
        runOnIdle { gridState.requestScrollToItem(0, scrollOffset = 10) }
        waitForIdle()

        // The grid scrolls such a tile into view first, which here takes longer than the drag.
        onNodeWithText("A").performTouchInput {
            down(topRight + HANDLE_INSET)
            repeat(2) { moveBy(Offset(viewConfiguration.touchSlop + 1f, 0f), delayMillis = 1) }
            up()
        }
        waitForIdle()
        reported.clear()
        onNodeWithText("C").performTouchInput { dragOnePlace(from = topRight + HANDLE_INSET) }
        waitForIdle()

        assertEquals(listOf("A", "B", "D", "C"), reported.single().take(4))
    }

    @Test
    fun aGridThatGoesAwayDuringADragReportsNothing() = runComposeUiTest {
        showGrid()

        onNodeWithText("A").performTouchInput {
            down(topRight + HANDLE_INSET)
            moveOnePlace()
        }
        waitForIdle()
        // As when Back leaves the screen while a finger still holds a tile.
        gridIsShown = false
        waitForIdle()

        assertEquals(emptyList(), reported)
    }

    @Test
    fun aHoverNamesTheHandle() = runComposeUiTest {
        showGrid()

        onNodeWithText("A").performMouseInput { moveTo(topRight + HANDLE_INSET) }

        waitUntilExactlyOneExists(hasText("Drag to reorder"))
    }

    @Test
    fun aRightClickOpensTheMenuThatMovesATile() = runComposeUiTest {
        showGrid()

        onNodeWithText("B").performMouseInput { rightClick() }
        onNodeWithText("Move earlier").performClick()

        assertEquals(listOf<List<String>>(listOf("B", "A", "C", "D", "E")), reported)
    }

    @Test
    fun aLongPressOpensTheMenuThatMovesATile() = runComposeUiTest {
        showGrid()

        onNodeWithText("B").performTouchInput { longClick(bottomLeft + Offset(4f, -4f)) }
        onNodeWithText("Move later").performClick()

        assertEquals(listOf<List<String>>(listOf("A", "C", "B", "D", "E")), reported)
    }

    @Test
    fun aTapOpensTheMenuToo() = runComposeUiTest {
        showGrid()

        onNodeWithText("B").performTouchInput { click(bottomLeft + Offset(4f, -4f)) }

        waitUntilExactlyOneExists(hasText("Move later"))
        assertEquals(emptyList(), reported)
    }

    @Test
    fun theKeyboardAloneMovesATileAndKeepsItsFocus() = runComposeUiTest {
        showGrid()

        onRoot().performKeyInput { pressKey(Key.Tab) }
        onNodeWithText("A").assertIsFocused()
        // The only choice of the first tile is "Move later".
        onRoot().performKeyInput { withKeyDown(Key.ShiftLeft) { pressKey(Key.F10) } }
        pickMenuItem("Move later", downPresses = 1)
        onNodeWithText("A").assertIsFocused()
        onRoot().performKeyInput { pressKey(Key.Menu) }
        pickMenuItem("Move later", downPresses = 2)

        assertEquals(listOf<List<String>>(listOf("B", "A", "C", "D", "E"), listOf("B", "C", "A", "D", "E")), reported)
        onNodeWithText("A").assertIsFocused()
    }

    @Test
    fun aScreenReaderMovesATileByItsActions() = runComposeUiTest {
        showGrid()

        act("C", "Move earlier")
        act("C", "Move earlier")
        act("D", "Move later")

        assertEquals(
            listOf<List<String>>(
                listOf("A", "C", "B", "D", "E"),
                listOf("C", "A", "B", "D", "E"),
                listOf("C", "A", "B", "E", "D"),
            ),
            reported,
        )
    }

    @Test
    fun aTileOffersOnlyTheMovesItCanMake() = runComposeUiTest {
        showGrid(listOf("A", "B", "C"))

        assertEquals(listOf("Move later"), actionsOf("A"))
        assertEquals(listOf("Move earlier", "Move later"), actionsOf("B"))
        assertEquals(listOf("Move earlier"), actionsOf("C"))
    }

    @Test
    fun aTileMovedToTheNextRowStaysInView() = runComposeUiTest {
        // Two rows of 100 dp fit, and the place after D is in the third.
        showGrid(('A'..'L').map { "$it" })

        act("D", "Move later")
        waitForIdle()

        onNodeWithText("D").assertIsDisplayed()
        // The tile takes the place after the one it swapped with, wholly inside the grid.
        assertEquals("E", reported.single()[3])
        val tile = onNodeWithText("D").fetchSemanticsNode()
        assertEquals(tile.size.height.toFloat(), tile.boundsInRoot.height)
    }

    @Test
    fun theFirstTileMovedLaterLeavesTheGridWhereItWas() = runComposeUiTest {
        showGrid(('A'..'L').map { "$it" })
        val top = onNodeWithText("A").fetchSemanticsNode().boundsInRoot.top

        repeat(2) { act("A", "Move later") }
        waitForIdle()

        // The grid would otherwise scroll along with the tile that was first.
        assertEquals(top, onNodeWithText("B").fetchSemanticsNode().boundsInRoot.top)
    }

    @Test
    fun newItemsReplaceTheOrder() = runComposeUiTest {
        var items by mutableStateOf(persistentListOf("A", "B", "C"))
        setContent {
            AniKansoTheme(colorSource = ColorSource.Vermilion) {
                ReorderableAdaptiveGrid(items, key = { it }, onReorder = { items = it.toPersistentList() }) { Text(it) }
            }
        }
        act("A", "Move later")

        // As when saving the order fails and the screen rolls it back.
        items = persistentListOf("A", "B", "C")
        waitForIdle()

        assertEquals(listOf("Move later"), actionsOf("A"))
    }

    /** Shows [items] in two columns of a grid that shows two rows of them. */
    private fun ComposeUiTest.showGrid(items: List<String> = listOf("A", "B", "C", "D", "E")) {
        var shown: ImmutableList<String> by mutableStateOf(items.toPersistentList())
        setContent {
            AniKansoTheme(colorSource = ColorSource.Vermilion) {
                if (!gridIsShown) return@AniKansoTheme
                ReorderableAdaptiveGrid(
                    items = shown,
                    key = { it },
                    onReorder = {
                        reported += it
                        shown = it
                    },
                    modifier = Modifier.requiredSize(width = 320.dp, height = 248.dp),
                    minColumnWidth = 128.dp,
                    state = gridState,
                ) { item ->
                    Text(item, Modifier.fillMaxWidth().height(100.dp))
                }
            }
        }
    }

    private fun ComposeUiTest.pickMenuItem(label: String, downPresses: Int) {
        waitUntilExactlyOneExists(hasText(label))
        onNodeWithText(label).performKeyInput {
            repeat(downPresses) { pressKey(Key.DirectionDown) }
            pressKey(Key.Enter)
        }
        waitForIdle()
    }

    private fun ComposeUiTest.customActionsOf(tile: String) =
        onNodeWithText(tile).fetchSemanticsNode().config.getOrNull(SemanticsActions.CustomActions).orEmpty()

    private fun ComposeUiTest.actionsOf(tile: String) = customActionsOf(tile).map { it.label }

    private fun ComposeUiTest.act(tile: String, action: String) {
        val move = customActionsOf(tile).single { it.label == action }
        runOnIdle { move.action() }
        waitForIdle()
    }
}

/** From a tile's top end corner to the middle of its handle, at the tests' density of 1. */
private val HANDLE_INSET = Offset(-24f, 24f)
private const val DRAG_STEPS = 10

/** A little more than a tile and its gap. */
private const val ONE_PLACE = 160f

private fun TouchInjectionScope.moveOnePlace() = repeat(DRAG_STEPS) { moveBy(Offset(ONE_PLACE / DRAG_STEPS, 0f)) }

private fun TouchInjectionScope.dragOnePlace(from: Offset, rest: Boolean = false) {
    down(from)
    if (rest) advanceEventTime(viewConfiguration.longPressTimeoutMillis * 2)
    moveOnePlace()
    up()
}

private fun MouseInjectionScope.dragOnePlace(from: Offset, rest: Boolean = false) {
    moveTo(from)
    press()
    if (rest) advanceEventTime(viewConfiguration.longPressTimeoutMillis * 2)
    repeat(DRAG_STEPS) { moveBy(Offset(ONE_PLACE / DRAG_STEPS, 0f)) }
    release()
}
