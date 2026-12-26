// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.presentation

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.designsystem.theme.ColorSource
import dev.vlamikx.anikanso.core.model.ScoreFormat
import dev.vlamikx.anikanso.feature.library.domain.SectionScore
import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test
import kotlin.test.assertEquals

private typealias TouchOrMouse = SemanticsNodeInteraction.() -> Unit

/** The control of each Score format. What is picked shows at once, as it does in the app. */
@OptIn(ExperimentalTestApi::class)
class ScoreRowTest {

    private var state by mutableStateOf<ScoreState?>(null)
    private val picked = mutableListOf<Double?>()
    private var storesAtOnce = true
    private val pickedSections = mutableListOf<Pair<String, Double>>()

    @Test
    fun theArrowKeysMoveTheHundredPointSliderByOne() = runComposeUiTest {
        show(ScoreState(ScoreFormat.POINT_100, shown = 73.0))
        press(listOf(Key.Tab, Key.Tab))
        slider("Score").assertIsFocused()

        press(listOf(Key.DirectionRight))
        press(listOf(Key.DirectionLeft, Key.DirectionLeft))

        assertEquals(listOf<Double?>(74.0, 73.0, 72.0), picked)
        slider("Score").assert(saysState("72"))
        field("Score").assertTextEquals("72")
    }

    @Test
    fun theKeyboardClearsAScoreAndGoesOn() = runComposeUiTest {
        show(ScoreState(ScoreFormat.POINT_10, shown = 7.0))
        press(listOf(Key.Tab, Key.Tab))
        onNodeWithContentDescription("Clear score").assertIsFocused()

        press(listOf(Key.Enter))

        assertEquals(listOf<Double?>(null), picked)
        onNodeWithContentDescription("Clear score").assertDoesNotExist()
        slider("Score").assertIsFocused().assert(saysState("Not scored"))
        // The lowest score, from none.
        press(listOf(Key.DirectionLeft))
        assertEquals(1.0, picked.last())
        press(listOf(Key.DirectionRight))
        assertEquals(2.0, picked.last())
    }

    @Test
    fun theKeyboardTypesTenthsAndStepsByOne() = runComposeUiTest {
        show(ScoreState(ScoreFormat.POINT_10_DECIMAL, shown = 7.5))
        press(listOf(Key.Tab, Key.Enter))
        assertEquals(listOf<Double?>(6.5), picked)

        press(listOf(Key.Tab))
        field("Score").assertIsFocused()
        // It is selected, so typing replaces it. A comma does too, and a letter doesn't.
        field("Score").performTextInput("9,4")
        field("Score").performTextInput("x")
        assertEquals(1, picked.size)
        press(listOf(Key.Enter))
        assertEquals(9.4, picked.last())
        field("Score").assertTextEquals("9.4")

        press(listOf(Key.Tab, Key.Enter))
        assertEquals(listOf(6.5, 9.4, 10.0), picked.toList())
        onNodeWithContentDescription("Score: +1").assertIsNotEnabled()
    }

    @Test
    fun aTypedScoreIsPickedWhenTheFocusLeavesAndNeverAboveTheHighest() = runComposeUiTest {
        show(ScoreState(ScoreFormat.POINT_100, shown = null))
        field("Score").requestFocus()
        waitForIdle()
        field("Score").performTextInput("400")
        press(listOf(Key.Tab))

        assertEquals(listOf<Double?>(100.0), picked)
        field("Score").assertTextEquals("100")

        // Leaving it as it is, or empty, picks nothing.
        field("Score").requestFocus()
        waitForIdle()
        press(listOf(Key.Backspace, Key.Tab))
        assertEquals(1, picked.size)
        field("Score").assertTextEquals("100")
    }

    @Test
    fun aTypedScoreIsPickedWhenTheSheetCloses() = runComposeUiTest {
        show(ScoreState(ScoreFormat.POINT_10_DECIMAL, shown = 7.5))
        field("Score").requestFocus()
        waitForIdle()
        field("Score").performTextInput("8")
        state = null
        waitForIdle()

        assertEquals(listOf<Double?>(8.0), picked)
    }

    @Test
    fun aStarOrASmileyIsPickedAndASecondTapKeepsIt() = runComposeUiTest {
        show(ScoreState(ScoreFormat.POINT_5, shown = 4.0))
        onNodeWithContentDescription("4 stars").assertIsSelected().performClick()
        assertEquals(emptyList(), picked)
        repeat(2) { onNodeWithContentDescription("1 star").performClick() }
        assertEquals(listOf<Double?>(1.0), picked)
        onNodeWithContentDescription("1 star").assertIsSelected()

        state = ScoreState(ScoreFormat.POINT_3, shown = null)
        repeat(2) { onNodeWithContentDescription("Average").performClick() }
        assertEquals(listOf<Double?>(1.0, 2.0), picked)
        onNodeWithContentDescription("Average").assertIsSelected()
    }

    @Test
    fun fastPicksAreAllKeptWhileTheyAreStoredOneByOne() = runComposeUiTest {
        storesAtOnce = false
        val stored = ScoreState(ScoreFormat.POINT_100, shown = 73.0)
        show(stored)
        press(listOf(Key.Tab, Key.Tab, Key.DirectionRight, Key.DirectionRight))
        state = stored.copy(shown = 74.0)
        waitForIdle()
        slider("Score").assert(saysState("75"))

        press(listOf(Key.DirectionRight))
        assertEquals(listOf<Double?>(74.0, 75.0, 76.0), picked)
        // Back at the score that is stored, which is a pick too: the 76 is on its way.
        press(listOf(Key.DirectionLeft, Key.DirectionLeft))
        assertEquals(74.0, picked.last())
        state = stored.copy(shown = 76.0)
        waitForIdle()
        field("Score").assertTextEquals("74")

        // One that wasn't picked here, from a Sync.
        state = stored.copy(shown = 20.0)
        waitForIdle()
        field("Score").assertTextEquals("20")
    }

    @Test
    fun aPickThatIsNeverStoredGivesWayToTheStoredScore() = runComposeUiTest {
        storesAtOnce = false
        show(ScoreState(ScoreFormat.POINT_100, shown = 73.0))
        press(listOf(Key.Tab, Key.Tab, Key.DirectionRight))
        field("Score").assertTextEquals("74")

        mainClock.advanceTimeBy(5_000)
        waitForIdle()

        field("Score").assertTextEquals("73")
    }

    @Test
    fun theSameStarsCanBePickedRightAfterClearingThem() = runComposeUiTest {
        storesAtOnce = false
        show(ScoreState(ScoreFormat.POINT_5, shown = 4.0))

        onNodeWithContentDescription("Clear score").performClick()
        onNodeWithContentDescription("4 stars").performClick()

        assertEquals(listOf(null, 4.0), picked)
    }

    @Test
    fun theNextDigitAfterEnterStartsANewNumber() = runComposeUiTest {
        show(ScoreState(ScoreFormat.POINT_100, shown = 73.0))
        press(listOf(Key.Tab))
        field("Score").performTextInput("85")
        press(listOf(Key.Enter))
        field("Score").performTextInput("9")
        press(listOf(Key.Enter))

        assertEquals(listOf<Double?>(85.0, 9.0), picked)
    }

    @Test
    fun aTapOnAFinishedNumberSelectsItAgain() = runComposeUiTest {
        show(ScoreState(ScoreFormat.POINT_10_DECIMAL, shown = 8.0))
        val touch: TouchOrMouse = { performTouchInput { click() } }
        val mouse: TouchOrMouse = { performMouseInput { click() } }
        for ((number, tap) in listOf(7, 6, 5, 4) zip listOf(touch, touch, mouse, mouse)) {
            field("Score").tap()
            // Longer than between the taps of a double one.
            mainClock.advanceTimeBy(1_000)
            waitForIdle()
            field("Score").performTextInput("$number")
            field("Score").performImeAction()
            waitForIdle()
        }
        assertEquals(listOf<Double?>(7.0, 6.0, 5.0, 4.0), picked)

        // While a number is being typed, a tap only moves the cursor.
        field("Score").performTextInput("9")
        field("Score").performTouchInput { click(centerRight) }
        waitForIdle()
        field("Score").performTextInput(".5")
        field("Score").performImeAction()
        assertEquals(9.5, picked.last())
    }

    @Test
    fun aScoreFromASyncLeavesWhatIsBeingTyped() = runComposeUiTest {
        val stored = ScoreState(ScoreFormat.POINT_100, shown = 73.0)
        show(stored)
        press(listOf(Key.Tab))
        field("Score").performTextInput("8")

        state = stored.copy(shown = 20.0)
        waitForIdle()
        field("Score").performTextInput("5")
        press(listOf(Key.Enter))

        assertEquals(listOf<Double?>(85.0), picked)
    }

    @Test
    fun clearingDropsWhatIsBeingTyped() = runComposeUiTest {
        show(ScoreState(ScoreFormat.POINT_100, shown = 73.0))
        press(listOf(Key.Tab))
        field("Score").performTextInput("8")

        onNodeWithContentDescription("Clear score").performClick()
        waitForIdle()
        state = null
        waitForIdle()

        assertEquals(null, picked.last())
    }

    @Test
    fun aTapOnTheSliderPicksItsStop() = runComposeUiTest {
        show(ScoreState(ScoreFormat.POINT_10, shown = 7.0))
        slider("Score").performTouchInput { click(percentOffset(0.9f, 0.5f)) }
        waitForIdle()
        assertEquals(listOf<Double?>(9.0), picked)
    }

    @Test
    fun aSectionHasItsOwnControlWithoutAnX() = runComposeUiTest {
        show(
            ScoreState(
                format = ScoreFormat.POINT_10_DECIMAL,
                shown = null,
                sections = persistentListOf(SectionScore("Story", 8.0), SectionScore("Audio", 0.0)),
            ),
        )
        onNodeWithContentDescription("Clear score").assertDoesNotExist()
        onNodeWithContentDescription("Audio: −1").assertIsNotEnabled()

        onNodeWithContentDescription("Audio: +1").assertIsEnabled().performClick()
        onNodeWithContentDescription("Story: −1").performClick()

        assertEquals(listOf("Audio" to 1.0, "Story" to 7.0), pickedSections)
        assertEquals(emptyList(), picked)
    }

    private fun ComposeUiTest.field(name: String) = onNode(hasContentDescription(name) and hasSetTextAction())

    private fun ComposeUiTest.slider(name: String) =
        onNode(hasContentDescription(name) and SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo))

    private fun saysState(text: String) = SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, text)

    /** Beside a tooltip that shows, the window with the controls is the first. */
    private fun ComposeUiTest.press(keys: List<Key>) = keys.forEach { key ->
        onAllNodes(isRoot())[0].performKeyInput { pressKey(key) }
        waitForIdle()
    }

    private fun ComposeUiTest.show(first: ScoreState) {
        state = first
        setContent {
            AniKansoTheme(colorSource = ColorSource.Vermilion) {
                state?.let { score ->
                    ScoreRow(
                        state = score,
                        onPick = {
                            picked += it
                            if (storesAtOnce) state = score.copy(shown = it)
                        },
                        onPickSection = { name, value -> pickedSections += name to value },
                    )
                }
            }
        }
        waitForIdle()
    }
}
