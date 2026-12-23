// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.designsystem.component

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.test.waitUntilExactlyOneExists
import dev.vlamikx.anikanso.core.designsystem.icon.AppIcons
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.designsystem.theme.ColorSource
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test
import kotlin.test.assertEquals

/** The chips that filter a list: what they say, and when a menu's picks apply. */
@OptIn(ExperimentalTestApi::class)
class FilterChipsTest {

    private var formats by mutableStateOf(emptySet<String>())
    private var shown by mutableStateOf(true)
    private val applied = mutableListOf<Set<String>>()

    @Test
    fun aFilterSaysItsNameAndThenItsValueToo() = runComposeUiTest {
        show()
        onNodeWithContentDescription("Format")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.DropdownList))

        formats = setOf("TV")
        onNodeWithContentDescription("Format: TV").assertExists().performMouseInput { moveTo(center) }

        waitUntilExactlyOneExists(hasText("Format: TV"))
    }

    @Test
    fun severalChoicesApplyTogetherWhenTheMenuCloses() = runComposeUiTest {
        show()

        onNodeWithContentDescription("Format").performClick()
        onNodeWithText("TV").performClick().assertIsOn()
        onNodeWithText("Movie").performClick().assertIsOn()
        assertEquals(emptyList(), applied)
        closeMenu()

        assertEquals(listOf(setOf("TV", "Movie")), applied)
    }

    /** As when the device is turned. */
    @Test
    fun choicesApplyWhenTheScreenGoesAwayUnderTheMenu() = runComposeUiTest {
        show()
        onNodeWithContentDescription("Format").performClick()
        onNodeWithText("TV").performClick()

        shown = false
        waitForIdle()

        assertEquals(listOf(setOf("TV")), applied)
    }

    @Test
    fun aMenuThatClosesAsItOpenedAppliesNothing() = runComposeUiTest {
        formats = setOf("TV")
        show()

        onNodeWithContentDescription("Format: TV").performClick()
        onNodeWithText("TV").performClick().assertIsOff().performClick()
        closeMenu()

        assertEquals(emptyList(), applied)
    }

    @Test
    fun oneOfAFewAppliesAtOnceAndClosesTheMenu() = runComposeUiTest {
        val picked = mutableListOf<String>()
        setContent {
            AniKansoTheme(colorSource = ColorSource.Vermilion) {
                SingleChoiceFilter(
                    filter = FilterLabel(AppIcons.Sort, "Sort", "Score"),
                    options = persistentListOf("Score", "Newest"),
                    selected = "Score",
                    onSelect = { picked += it },
                    label = { it },
                )
            }
        }

        onNodeWithContentDescription("Sort: Score").performClick()
        onNodeWithText("Score").assertIsSelected()
        onNodeWithText("Newest").performClick()

        assertEquals(listOf("Newest"), picked)
        onNodeWithText("Newest").assertDoesNotExist()
    }

    @Test
    fun aFilterWithNothingToPickIsDisabled() = runComposeUiTest {
        show(options = persistentListOf())

        onNodeWithContentDescription("Format").assertIsNotEnabled()
    }

    /** "Clear" goes away with the filters. The keyboard goes on from the first of them. */
    @Test
    fun clearEndsTheRowWhileAFilterIsSetAndGivesTheFocusBack() = runComposeUiTest {
        show()
        onNodeWithContentDescription("Clear filters").assertDoesNotExist()
        formats = setOf("TV")

        onAllNodes(isRoot()).onFirst().performKeyInput { repeat(2) { pressKey(Key.Tab) } }
        onNodeWithContentDescription("Clear filters").assertIsFocused()
        onAllNodes(isRoot()).onFirst().performKeyInput { pressKey(Key.Enter) }
        waitForIdle()

        onNodeWithContentDescription("Clear filters").assertDoesNotExist()
        onNodeWithContentDescription("Format").assertIsFocused()
    }

    private fun ComposeUiTest.show(options: ImmutableList<String> = persistentListOf("TV", "Movie")) {
        setContent {
            AniKansoTheme(colorSource = ColorSource.Vermilion) {
                if (!shown) return@AniKansoTheme
                FilterRow(onClear = { formats = emptySet() }.takeIf { formats.isNotEmpty() }, Modifier.fillMaxSize()) {
                    MultiChoiceFilter(
                        filter = FilterLabel(AppIcons.Format, "Format", formats.joinToString().ifEmpty { null }),
                        options = options,
                        selected = formats,
                        onApply = {
                            applied += it
                            formats = it
                        },
                        label = { it },
                    )
                }
            }
        }
    }

    private fun ComposeUiTest.closeMenu() {
        // As someone who clicks beside it.
        onAllNodes(isRoot()).onFirst().performMouseInput { click(bottomRight) }
        waitForIdle()
    }
}
