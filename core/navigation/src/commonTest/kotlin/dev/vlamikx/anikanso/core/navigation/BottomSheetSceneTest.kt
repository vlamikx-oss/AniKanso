// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.ui.NavDisplay
import kotlinx.coroutines.CompletableDeferred
import kotlin.test.Test
import kotlin.test.assertEquals

/** A sheet over a list and its detail, in a frame that needs no Material. The tests run on the desktop. */
@OptIn(ExperimentalTestApi::class)
class BottomSheetSceneTest {

    private data object ListPage : NavKey

    private data object DetailPage : NavKey

    private data object Sheet : NavKey

    private val backStack = mutableStateListOf<NavKey>(ListPage, DetailPage, Sheet)
    private var width by mutableStateOf(1000.dp)

    /** The frame's own way out, as a click beside the sheet or Escape is. */
    private var dismiss: () -> Unit = {}
    private val hidden = CompletableDeferred<Unit>()

    private val frame = object : SheetFrame {
        @Composable
        override fun Sheet(closing: SheetClosing, onDismiss: () -> Unit, content: @Composable () -> Unit) {
            SideEffect {
                dismiss = onDismiss
                closing.with { hidden.await() }
            }
            Box(Modifier.testTag("frame")) { content() }
        }
    }

    @Test
    fun theSheetIsOverWhatTheOtherStrategiesMakeOfTheRest() = runComposeUiTest {
        show()

        assertShown("list", "detail", "sheet")
        onNodeWithTag("frame").assertIsDisplayed()
    }

    /** `NavDisplay` went blank for the Material list-detail scene here. */
    @Test
    fun afterAResizeUnderTheSheetTheScreensBelowAreThereOnceItCloses() {
        for ((from, to) in listOf(1000.dp to 400.dp, 400.dp to 1000.dp)) {
            runComposeUiTest {
                backStack.reset()
                width = from
                show()
                width = to
                waitForIdle()
                onNodeWithText("sheet").assertIsDisplayed()

                hidden.complete(Unit)
                dismiss()
                waitForIdle()

                assertEquals(listOf<NavKey>(ListPage, DetailPage), backStack.toList())
                onNodeWithText("sheet").assertDoesNotExist()
                if (to > 600.dp) assertShown("list", "detail") else assertShown("detail")

                backStack.removeLast()
                waitForIdle()
                assertShown("list")
            }
        }
    }

    @Test
    fun aSheetThatTheAppClosesStaysUntilItHasSlidAway() = runComposeUiTest {
        show()

        backStack.removeLast()
        waitForIdle()
        onNodeWithText("sheet").assertIsDisplayed()
        // Escape while it does must not take the detail with it.
        dismiss()
        assertEquals(listOf<NavKey>(ListPage, DetailPage), backStack.toList())

        hidden.complete(Unit)
        waitForIdle()
        onNodeWithText("sheet").assertDoesNotExist()
    }

    @Test
    fun aSheetWithNothingBelowIsAScreen() = runComposeUiTest {
        backStack.removeRange(0, 2)
        show()

        assertShown("sheet")
        onNodeWithTag("frame").assertDoesNotExist()
    }

    private fun MutableList<NavKey>.reset() {
        clear()
        addAll(listOf(ListPage, DetailPage, Sheet))
    }

    private fun ComposeUiTest.assertShown(vararg texts: String) =
        texts.forEach { onNodeWithText(it).assertIsDisplayed() }

    private fun ComposeUiTest.show() {
        setContent { Window(width) }
        waitForIdle()
    }

    @Composable
    private fun Window(width: Dp) = Box(Modifier.requiredWidth(width).fillMaxHeight()) {
        NavDisplay(
            backStack = backStack,
            onBack = { backStack.removeLast() },
            sceneStrategies = listOf(
                BottomSheetSceneStrategy(frame),
                rememberListDetailSceneStrategy(paneSeparator = {}, availableWidth = width),
            ),
            entryProvider = entryProvider {
                entry<ListPage>(metadata = ListDetailPanes.list()) { BasicText("list") }
                entry<DetailPage>(metadata = ListDetailPanes.detail()) { BasicText("detail") }
                entry<Sheet>(metadata = BottomSheet.metadata()) { BasicText("sheet") }
            },
        )
    }
}
