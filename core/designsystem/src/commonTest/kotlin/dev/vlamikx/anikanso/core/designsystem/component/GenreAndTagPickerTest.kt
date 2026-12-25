// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.designsystem.component

import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasProgressBarRangeInfo
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.v2.runComposeUiTest
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.designsystem.theme.ColorSource
import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test
import kotlin.test.assertEquals

/** The picker of genres and tags. The test's window is wide enough for the dialog. */
@OptIn(ExperimentalTestApi::class)
class GenreAndTagPickerTest {

    private var options by mutableStateOf<GenreAndTagOptions?>(
        GenreAndTagOptions(
            genres = persistentListOf("Action", "Comedy", "Drama"),
            tags = persistentListOf(
                TagGroup("Theme · Arts", persistentListOf("Drawing", "Food")),
                TagGroup("Theme · Drama", persistentListOf("Revenge")),
            ),
        ),
    )
    private val closed = mutableListOf<Pair<Picks, Picks>>()

    @Test
    fun aNameGoesFromIncludedToExcludedToOff() {
        val included = Picks().cycle("Drama")
        val excluded = included.cycle("Drama")

        assertEquals(Picks(included = setOf("Drama")), included)
        assertEquals(Picks(excluded = setOf("Drama")), excluded)
        assertEquals(Picks(), excluded.cycle("Drama"))
        assertEquals(Picks(setOf("Action"), setOf("Drama")), excluded.cycle("Action"))
    }

    @Test
    fun aClickSaysWhatTheNameIsNowAndWhatTheNextOneDoes() = runComposeUiTest {
        show()

        onNodeWithText("Drama").assertIsNotSelected().assert(clicksTo("include")).performClick()
        onNodeWithText("Drama").assertIsSelected().assert(isNow("Included")).assert(clicksTo("exclude")).performClick()
        onNodeWithText("Drama").assertIsSelected().assert(isNow("Excluded")).assert(clicksTo("turn off")).performClick()
        onNodeWithText("Drama").assertIsNotSelected()
    }

    @Test
    fun whatIsPickedOnBothTabsIsGivenOnceItCloses() = runComposeUiTest {
        show(genres = Picks(included = setOf("Action")))

        repeat(2) { onNodeWithText("Drama").performClick() }
        onNodeWithText("Tags").performClick()
        onNodeWithText("Food").performClick()
        assertEquals(emptyList(), closed)
        onNodeWithText("Done").performClick()

        val genres = Picks(included = setOf("Action"), excluded = setOf("Drama"))
        assertEquals(listOf(genres to Picks(included = setOf("Food"))), closed)
    }

    @Test
    fun clearTurnsEveryNameOffAndGoesAway() = runComposeUiTest {
        show(genres = Picks(included = setOf("Action")), tags = Picks(excluded = setOf("Food")))

        onNodeWithText("Clear").performClick()

        onNodeWithText("Clear").assertDoesNotExist()
        onNodeWithText("Action").assertIsNotSelected()
        // A tap leaves the field alone, which would open the on-screen keyboard.
        onNodeWithContentDescription("Filter genres").assertIsNotFocused()
        onNodeWithText("Done").performClick()
        assertEquals(listOf(Picks() to Picks()), closed)
    }

    @Test
    fun theTagsAreUnderTheirCategoriesAndTheFilterFindsThemByName() = runComposeUiTest {
        show()
        onNodeWithText("Tags").performClick()
        onNodeWithText("Theme · Arts").assertIsDisplayed()
        onNodeWithText("Revenge").assertIsDisplayed()

        onNodeWithContentDescription("Filter tags").performTextInput(" fOO")

        onNodeWithText("Food").assertIsDisplayed()
        onNodeWithText("Drawing").assertDoesNotExist()
        onNodeWithText("Theme · Drama").assertDoesNotExist()
        // The tabs share it.
        onNodeWithText("Genres").performClick()
        onNodeWithText("No matches").assertIsDisplayed()
        onNodeWithContentDescription("Clear").performClick()
        onNodeWithText("Drama").assertIsDisplayed()
    }

    /** As the Library, whose entries have no tags to filter by. */
    @Test
    fun theGenresAloneHaveNoTabs() = runComposeUiTest {
        show(hasTags = false)

        onNodeWithText("Drama").assertIsDisplayed()
        onNodeWithText("Tags").assertDoesNotExist()
        onNodeWithText("Genres & tags").assertDoesNotExist()
        onNodeWithText("Genres").assertIsDisplayed()
    }

    @Test
    fun itShowsPlaceholdersOrWhyThereAreNoneUntilTheOptionsAreThere() = runComposeUiTest {
        val all = options
        options = null
        var failure by mutableStateOf<String?>(null)
        setContent {
            AniKansoTheme(colorSource = ColorSource.Vermilion) {
                GenreAndTagPicker(
                    options = options,
                    genres = Picks(),
                    tags = Picks(),
                    onClose = { _, _ -> },
                    instead = failure?.let { { Text(it) } },
                )
            }
        }
        onNode(hasProgressBarRangeInfo(ProgressBarRangeInfo.Indeterminate)).assertExists()

        failure = "Offline"
        onNodeWithText("Offline").assertIsDisplayed()

        options = all
        onNodeWithText("Drama").assertIsDisplayed()
        onNodeWithText("Offline").assertDoesNotExist()
    }

    @Test
    fun thePicksCanBeClearedWhileThereIsNothingToPickFrom() = runComposeUiTest {
        setContent {
            AniKansoTheme(colorSource = ColorSource.Vermilion) {
                GenreAndTagPicker(
                    options = null,
                    genres = Picks(included = setOf("Drama")),
                    tags = Picks(),
                    onClose = { genres, tags -> closed += genres to tags },
                    instead = { Text("Offline") },
                )
            }
        }

        // With the keyboard, which keeps its place in the picker though the button goes away.
        onNodeWithText("Clear").requestFocus()
        onNodeWithText("Clear").performKeyInput { pressKey(Key.Enter) }
        onNodeWithText("Clear").assertDoesNotExist()
        onNodeWithText("Done").assertIsFocused()
        onNodeWithText("Done").performClick()

        assertEquals(listOf(Picks() to Picks()), closed)
    }

    private fun isNow(state: String) = SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, state)

    private fun clicksTo(label: String) = SemanticsMatcher("clicks to $label") {
        it.config.getOrElseNullable(SemanticsActions.OnClick) { null }?.label == label
    }

    private fun ComposeUiTest.show(genres: Picks = Picks(), tags: Picks = Picks(), hasTags: Boolean = true) {
        setContent {
            AniKansoTheme(colorSource = ColorSource.Vermilion) {
                GenreAndTagPicker(options, genres, tags, onClose = { g, t -> closed += g to t }, hasTags = hasTags)
            }
        }
    }
}
