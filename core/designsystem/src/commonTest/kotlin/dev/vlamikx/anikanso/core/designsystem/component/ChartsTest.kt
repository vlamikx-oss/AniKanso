// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.designsystem.component

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.test.waitUntilDoesNotExist
import androidx.compose.ui.test.waitUntilExactlyOneExists
import androidx.compose.ui.unit.dp
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.designsystem.theme.ColorSource
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlin.test.Test

/** Each value of a chart in a tooltip, for a mouse, a finger and the keyboard, and all of them for a screen reader. */
@OptIn(ExperimentalTestApi::class)
class ChartsTest {

    @Test
    fun aScreenReaderHearsEveryValueOfAChartAndNothingTwice() = runComposeUiTest {
        show()

        onNodeWithContentDescription(SCORES).assertExists()
        // The empty part is no value.
        onNodeWithContentDescription(STATUSES).assertExists()
        for (part in listOf("7", "9", "Watching", "3 · 75%")) onNodeWithText(part).assertDoesNotExist()
    }

    @Test
    fun hoveringShowsAValue() = runComposeUiTest {
        show()

        onNodeWithContentDescription(SCORES).performMouseInput { moveTo(Offset(width * 0.75f, height / 2f)) }
        waitUntilExactlyOneExists(hasText("9: 1 person"))

        onNodeWithContentDescription(STATUSES).performMouseInput { moveTo(Offset(width * 0.5f, 5f)) }
        waitUntilExactlyOneExists(hasText("Watching: 3 people, 75%"))

        // A quarter of the bar is the other part.
        onNodeWithContentDescription(STATUSES).performMouseInput { moveTo(Offset(width * 0.8f, 5f)) }
        waitUntilExactlyOneExists(hasText("Planning: 1 person, 25%"))
    }

    @Test
    fun aTapShowsAValueAlsoAboveALowBar() = runComposeUiTest {
        show()

        onNodeWithContentDescription(SCORES).performTouchInput { click(Offset(width * 0.75f, 2f)) }

        waitUntilExactlyOneExists(hasText("9: 1 person"))
    }

    @Test
    fun theKeyboardStopsOnceAtAChartAndTheArrowsGoThroughIt() = runComposeUiTest {
        show()

        press(Key.Tab)
        waitUntilExactlyOneExists(hasText("7: 2 people"))
        press(Key.DirectionRight)
        waitUntilExactlyOneExists(hasText("9: 1 person"))
        press(Key.DirectionLeft)
        waitUntilExactlyOneExists(hasText("7: 2 people"))
        press(Key.Tab)
        waitUntilExactlyOneExists(hasText("Watching: 3 people, 75%"))
        waitUntilDoesNotExist(hasText("7: 2 people"))
    }

    @Test
    fun aChartThatIsTooWideCanStartAtItsLastBars() = runComposeUiTest {
        val years = (1990..2026).map { VerticalBar("$it", 1, "$it: 1 title") }.toImmutableList()
        setContent {
            AniKansoTheme(colorSource = ColorSource.Vermilion) {
                Column(Modifier.width(300.dp)) { VerticalBars("Years", years, startsAtEnd = true) }
            }
        }

        onNodeWithContentDescription("Years: ", substring = true)
            .performTouchInput { click(Offset(width - 5f, height / 2f)) }
        waitUntilExactlyOneExists(hasText("2026: 1 title"))

        press(Key.Tab)
        press(Key.DirectionLeft)
        waitUntilExactlyOneExists(hasText("2025: 1 title"))
    }

    private fun ComposeUiTest.press(key: Key) = onAllNodes(isRoot()).onFirst().performKeyInput { pressKey(key) }

    private fun ComposeUiTest.show() = setContent { Charts() }
}

private const val SCORES = "Scores: 7: 2 people; 9: 1 person"
private const val STATUSES = "Statuses: Watching: 3 people, 75%; Planning: 1 person, 25%"

@Composable
private fun Charts() {
    AniKansoTheme(colorSource = ColorSource.Vermilion) {
        Column(Modifier.width(300.dp)) {
            VerticalBars(
                "Scores",
                persistentListOf(VerticalBar("7", 2, "7: 2 people"), VerticalBar("9", 1, "9: 1 person")),
            )
            StackedBar(
                "Statuses",
                persistentListOf(
                    BarSegment("Watching", 3, "3 · 75%", "Watching: 3 people, 75%"),
                    BarSegment("Rewatching", 0, "0 · 0%", "Rewatching: 0 people, 0%"),
                    BarSegment("Planning", 1, "1 · 25%", "Planning: 1 person, 25%"),
                ),
            )
        }
    }
}
