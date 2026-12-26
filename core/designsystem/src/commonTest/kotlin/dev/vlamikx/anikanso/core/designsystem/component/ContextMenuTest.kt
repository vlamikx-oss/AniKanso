// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.designsystem.component

import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.rightClick
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.test.waitUntilExactlyOneExists
import androidx.compose.ui.test.withKeyDown
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.designsystem.theme.ColorSource
import kotlinx.collections.immutable.persistentListOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The menu of a [ClickableSurface], opened by a mouse, a keyboard or a screen reader. */
@OptIn(ExperimentalTestApi::class)
class ContextMenuTest {

    @Test
    fun aRightClickOpensTheMenuAndDoesNotClickTheRow() = runComposeUiTest {
        val picked = mutableListOf<String>()
        setContent { RowWithMenu(onPick = { picked += it }, onClick = { picked += "the row" }) }

        onNodeWithText("Row").performMouseInput { rightClick() }
        onNodeWithText("Copy").performSemanticsAction(SemanticsActions.OnClick)

        assertEquals(listOf("Copy"), picked)
    }

    @Test
    fun theKeyboardOpensTheMenuAndPicksAnItem() = runComposeUiTest {
        val picked = mutableListOf<String>()
        setContent { RowWithMenu(onPick = { picked += it }) }

        onRoot().performKeyInput { pressKey(Key.Tab) }
        onNodeWithText("Row").assertIsFocused()
        onRoot().performKeyInput { withKeyDown(Key.ShiftLeft) { pressKey(Key.F10) } }
        waitUntilExactlyOneExists(hasText("Copy"))
        // The menu takes the focus, so the arrow keys move through its items.
        onNodeWithText("Copy").performKeyInput {
            pressKey(Key.DirectionDown)
            pressKey(Key.DirectionDown)
            pressKey(Key.Enter)
        }

        assertEquals(listOf("Share"), picked)
    }

    @Test
    fun aMenuOpenedFromTheKeyboardOpensBelowTheRow() = runComposeUiTest {
        setContent { RowWithMenu(onPick = {}) }

        onRoot().performKeyInput {
            pressKey(Key.Tab)
            withKeyDown(Key.ShiftLeft) { pressKey(Key.F10) }
        }
        waitUntilExactlyOneExists(hasText("Copy"))

        val row = onNodeWithText("Row").fetchSemanticsNode().boundsInWindow
        val firstItem = onNodeWithText("Copy").fetchSemanticsNode().boundsInWindow
        assertTrue(
            firstItem.top >= row.bottom,
            "The menu starts at ${firstItem.top}, above the row's end ${row.bottom}",
        )
    }

    @Test
    fun aLongPressOpensTheMenuUnlessTheRowHasSomethingElseForIt() = runComposeUiTest {
        val picked = mutableListOf<String>()
        var longPress by mutableStateOf<ContextMenuItem?>(ContextMenuItem("Copy") { picked += "Copy" })
        setContent { RowWithMenu(onPick = {}, onClick = { picked += "the row" }, longPress = longPress) }

        onNodeWithText("Row").performTouchInput { longClick() }
        onNodeWithText("Copy").assertDoesNotExist()
        assertEquals(listOf("Copy"), picked)

        longPress = null
        waitForIdle()
        onNodeWithText("Row").performTouchInput { longClick() }
        onNodeWithText("Copy").assertExists()
        assertEquals(listOf("Copy"), picked)
    }

    @Test
    fun aScreenReaderGetsEachItemAsAnAction() = runComposeUiTest {
        val picked = mutableListOf<String>()
        setContent { RowWithMenu(onPick = { picked += it }) }

        val actions = onNodeWithText("Row").fetchSemanticsNode().config[SemanticsActions.CustomActions]
        assertTrue(actions.single { it.label == "Share" }.action())

        assertEquals(listOf("Share"), picked)
    }
}

@androidx.compose.runtime.Composable
private fun RowWithMenu(onPick: (String) -> Unit, onClick: () -> Unit = {}, longPress: ContextMenuItem? = null) {
    AniKansoTheme(colorSource = ColorSource.Vermilion) {
        ClickableSurface(
            onClick = onClick,
            contextMenu = persistentListOf(
                ContextMenuItem("Copy") { onPick("Copy") },
                ContextMenuItem("Share") { onPick("Share") },
            ),
            longPress = longPress,
        ) {
            Text("Row")
        }
    }
}
