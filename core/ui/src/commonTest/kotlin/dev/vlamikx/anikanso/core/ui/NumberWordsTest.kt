// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.ui

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class NumberWordsTest {

    @Test
    fun aLargeCountIsInGroupsOfThreeDigits() {
        val counts = mapOf(0 to "0", 950 to "950", 1_204 to "1,204", 125_312 to "125,312", 1_234_567 to "1,234,567")
        for ((count, words) in counts) assertSays(words) { groupedCount(count) }
    }

    @Test
    fun aShareIsAWholePercentageAndSomethingIsNeverNothing() {
        val shares = mapOf(
            (0 to 9) to "0%",
            (0 to 0) to "0%",
            (1 to 1_000) to "<1%",
            (1 to 3) to "33%",
            (2 to 3) to "67%",
            (9 to 9) to "100%",
            (1_500_000_000 to 2_000_000_000) to "75%",
        )
        for ((share, words) in shares) assertSays(words) { shareInWords(share.first, share.second) }
    }

    private fun assertSays(words: String, text: @Composable () -> String) = runComposeUiTest {
        setContent { Text(text()) }
        onNodeWithText(words).assertIsDisplayed()
    }
}
