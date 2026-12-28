// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.designsystem.motion

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ComposeUiTestConfig
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class MotionTest {

    private var visible by mutableStateOf(false)
    private var state by mutableStateOf("Loading")

    @Test
    fun aNeighbourMakesRoomLittleByLittle() = runComposeUiTest {
        showRow()
        assertEquals(0.dp, neighbour())

        mainClock.autoAdvance = false
        visible = true
        mainClock.advanceTimeBy(HALFWAY)
        assertTrue(neighbour() > 0.dp && neighbour() < Width, "at ${neighbour()}")

        mainClock.autoAdvance = true
        assertEquals(Width, neighbour())
        visible = false
        assertEquals(0.dp, neighbour())
        onNodeWithText("New").assertDoesNotExist()
    }

    @Test
    fun withAnimationsRemovedItIsThereAtOnce() = runComposeUiTest(ComposeUiTestConfig(effectContext = NoMotion)) {
        showRow()

        mainClock.autoAdvance = false
        visible = true
        repeat(FEW_FRAMES) { mainClock.advanceTimeByFrame() }

        assertEquals(Width, neighbour())
    }

    @Test
    fun whatGoesKeepsItsLastValue() = runComposeUiTest {
        var value by mutableStateOf<String?>("Filters")
        setContent { AniKansoTheme { Column { Appearing(value) { Text(it) } } } }

        mainClock.autoAdvance = false
        value = null
        repeat(FEW_FRAMES) { mainClock.advanceTimeByFrame() }
        onNodeWithText("Filters").assertExists()

        mainClock.autoAdvance = true
        onNodeWithText("Filters").assertDoesNotExist()
    }

    @Test
    fun oneContentGivesWayToTheOther() = runComposeUiTest {
        setContent { AniKansoTheme { Swapping(state, contentKey = { it.take(1) }) { Text(it) } } }

        mainClock.autoAdvance = false
        state = "Done"
        repeat(FEW_FRAMES) { mainClock.advanceTimeByFrame() }
        // Both, while one fades into the other.
        onNodeWithText("Loading").assertExists()
        onNodeWithText("Done").assertExists()

        mainClock.autoAdvance = true
        onNodeWithText("Loading").assertDoesNotExist()
        onNodeWithText("Done").assertExists()
    }

    @Test
    fun whatHasTheSameKeyChangesAtOnce() = runComposeUiTest {
        setContent { AniKansoTheme { Swapping(state, contentKey = { it.take(1) }) { Text(it) } } }

        mainClock.autoAdvance = false
        state = "Loaded"
        repeat(FEW_FRAMES) { mainClock.advanceTimeByFrame() }

        onNodeWithText("Loading").assertDoesNotExist()
        onNodeWithText("Loaded").assertExists()
    }

    @Test
    fun aCountRisesAsItGoesUpAndSinksAsItGoesDown() = runComposeUiTest {
        var count by mutableIntStateOf(7)
        setContent { AniKansoTheme { Counting(count) { Text("$it") } } }
        val top = onNodeWithText("7").getUnclippedBoundsInRoot().top

        mainClock.autoAdvance = false
        count = 8
        repeat(FEW_FRAMES) { mainClock.advanceTimeByFrame() }
        assertTrue(onNodeWithText("8").getUnclippedBoundsInRoot().top > top)
        assertTrue(onNodeWithText("7").getUnclippedBoundsInRoot().top < top)

        mainClock.autoAdvance = true
        onNodeWithText("7").assertDoesNotExist()
        assertEquals(top, onNodeWithText("8").getUnclippedBoundsInRoot().top)

        mainClock.autoAdvance = false
        count = 7
        repeat(FEW_FRAMES) { mainClock.advanceTimeByFrame() }
        assertTrue(onNodeWithText("7").getUnclippedBoundsInRoot().top < top)
    }

    private fun ComposeUiTest.showRow() = setContent {
        AniKansoTheme {
            Row {
                Appearing(visible) { Text("New", Modifier.size(Width)) }
                Text("Neighbour")
            }
        }
    }

    private fun ComposeUiTest.neighbour(): Dp = onNodeWithText("Neighbour").getUnclippedBoundsInRoot().left
}

/** What Android gives Compose while the system removes animations. */
private object NoMotion : MotionDurationScale {
    override val scaleFactor = 0f
}

private val Width = 100.dp
private const val HALFWAY = 80L
private const val FEW_FRAMES = 3
