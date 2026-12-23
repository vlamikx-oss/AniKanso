// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.designsystem.component

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEqualTo
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test
import kotlin.test.assertEquals

/** The search field and the chips under it. */
@OptIn(ExperimentalTestApi::class)
class SearchFieldTest {

    private val text = TextFieldState()
    private var searches = 0

    @Test
    fun itSaysWhatItSearchesUntilThereIsText() = runComposeUiTest {
        showField()
        onNodeWithText("Search titles").assertIsDisplayed()
        onNodeWithContentDescription("Clear").assertDoesNotExist()

        text.edit { append("Harbour") }

        onNodeWithText("Search titles").assertDoesNotExist()
        onNodeWithContentDescription("Clear").performClick()
        assertEquals("", text.text.toString())
        onNodeWithTag(FIELD).assertIsFocused()
    }

    @Test
    fun enterSearches() = runComposeUiTest {
        showField(focusOnOpen = true)

        onNodeWithTag(FIELD).performKeyInput { pressKey(Key.Enter) }

        assertEquals(1, searches)
        assertEquals("", text.text.toString())
    }

    @Test
    fun itHasTheFocusWhenItOpensButNotWhenSomeoneComesBack() = runComposeUiTest {
        var shown by mutableStateOf(true)
        setContent {
            val screens = rememberSaveableStateHolder()
            if (shown) screens.SaveableStateProvider("search") { Field(focusOnOpen = true) } else Text("A result")
        }
        onNodeWithTag(FIELD).assertIsFocused()

        shown = false
        waitForIdle()
        shown = true
        waitForIdle()

        onNodeWithTag(FIELD).assertIsNotFocused()
    }

    @Test
    fun oneChipIsSelectedAndAnotherCanBePicked() = runComposeUiTest {
        val picked = mutableListOf<String>()
        setContent { Chips(selected = "Anime", onSelect = { picked += it }) }

        onNodeWithText("Anime").assertIsSelected()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.RadioButton))
        onNodeWithText("Manga").performClick()

        assertEquals(listOf("Manga"), picked)
    }

    @Test
    fun theSelectedChipScrollsIntoView() = runComposeUiTest {
        setContent { Column(Modifier.width(200.dp)) { Chips(selected = "Studios") } }

        onNodeWithText("Studios").assertIsDisplayed()
    }

    @Test
    fun theSelectedChipKeepsTheMarginWhenItScrollsIntoView() = runComposeUiTest {
        setContent {
            Column(Modifier.width(200.dp).testTag(CHIPS)) {
                Chips(selected = "Studios", contentPadding = PaddingValues(horizontal = 16.dp))
            }
        }

        val end = onNodeWithTag(CHIPS).getBoundsInRoot().right
        onNodeWithText("Studios").getBoundsInRoot().right.assertIsEqualTo(end - 16.dp, "end of the chip")
    }

    private fun ComposeUiTest.showField(focusOnOpen: Boolean = false) = setContent { Field(focusOnOpen) }

    @Composable
    private fun Field(focusOnOpen: Boolean) {
        SearchField(
            text = text,
            placeholder = "Search titles",
            onSearch = { searches++ },
            backButton = {},
            fieldModifier = Modifier.testTag(FIELD),
            focusOnOpen = focusOnOpen,
        )
    }

    @Composable
    private fun Chips(
        selected: String,
        contentPadding: PaddingValues = PaddingValues(),
        onSelect: (String) -> Unit = {},
    ) {
        ChoiceChips(
            options = persistentListOf("Anime", "Manga", "Characters", "Staff", "Studios"),
            selected = selected,
            onSelect = onSelect,
            label = { it },
            contentPadding = contentPadding,
        )
    }
}

private const val FIELD = "field"
private const val CHIPS = "chips"
