// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.designsystem.component

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.v2.runComposeUiTest
import androidx.compose.ui.unit.dp
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.designsystem.theme.ColorSource
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class RefreshBoxTest {

    /** A little below the top: at the top itself the wheel does nothing at all. */
    private val list = LazyListState(firstVisibleItemIndex = 0, firstVisibleItemScrollOffset = 20)
    private var refreshes = 0

    /** Material's box keeps what the wheel pulled, with its icon, and takes it back from the next turn down. */
    @Test
    fun theWheelPullsNothingDownPastTheTop() = runComposeUiTest {
        showList()

        turnWheel(-3f)
        assertFalse(list.canScrollBackward)
        turnWheel(1f)

        assertTrue(list.canScrollBackward, "the first turn down didn't scroll the list")
        assertEquals(0, refreshes)
    }

    @Test
    fun aFingerStillPullsToRefresh() = runComposeUiTest {
        showList()

        onRoot().performTouchInput { swipeDown() }
        waitForIdle()

        assertEquals(1, refreshes)
    }

    /** On a computer with a touch screen. */
    @Test
    fun aFingerPullsToRefreshAfterTheWheelWasUsed() = runComposeUiTest {
        showList()

        turnWheel(-3f)
        onRoot().performTouchInput { swipeDown() }
        waitForIdle()

        assertEquals(1, refreshes)
    }

    private fun ComposeUiTest.turnWheel(notches: Float) {
        onRoot().performMouseInput {
            moveTo(center)
            scroll(notches)
        }
        waitForIdle()
    }

    private fun ComposeUiTest.showList() = setContent {
        AniKansoTheme(colorSource = ColorSource.Vermilion) {
            RefreshBox(refreshing = false, onRefresh = { refreshes++ }, modifier = Modifier.fillMaxSize()) {
                LazyColumn(Modifier.fillMaxSize(), state = list) {
                    items(count = 100) { Text("Title $it", Modifier.height(48.dp)) }
                }
            }
        }
    }
}
