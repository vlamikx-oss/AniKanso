// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.ui

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import dev.vlamikx.anikanso.core.model.PartialDate
import dev.vlamikx.anikanso.core.model.PersonDate
import kotlinx.datetime.LocalTime
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class DateWordsTest {

    @Test
    fun aDateSaysWhatIsKnownOfIt() {
        val dates = mapOf(
            PartialDate(2026, 10, 2) to "Oct 2, 2026",
            PartialDate(2026, 10) to "Oct 2026",
            PartialDate(2026) to "2026",
            // A day of no month says nothing.
            PartialDate(2026, day = 2) to "2026",
            PartialDate(2026, month = 13) to "2026",
        )
        for ((date, words) in dates) assertSays(words) { date.inWords() }
    }

    @Test
    fun aBirthdaySaysWhatIsKnownOfIt() {
        val dates = mapOf(
            PersonDate(2044, 6, 26) to "Jun 26, 2044",
            PersonDate(2044) to "2044",
            PersonDate(month = 6, day = 26) to "Jun 26",
            PersonDate(month = 6) to "Jun",
            // A day of no month says nothing.
            PersonDate(day = 26) to "unknown",
            PersonDate(month = 13, day = 26) to "unknown",
        )
        for ((date, words) in dates) assertSays(words) { date.inWords() ?: "unknown" }
    }

    @Test
    fun aTimeFollowsTheClock() {
        val times = mapOf(
            LocalTime(0, 5) to ("00:05" to "12:05 AM"),
            LocalTime(9, 30) to ("09:30" to "9:30 AM"),
            LocalTime(12, 0) to ("12:00" to "12:00 PM"),
            LocalTime(21, 5) to ("21:05" to "9:05 PM"),
        )
        for ((time, words) in times) {
            assertSays(words.first) { time.inWords(is24Hour = true) }
            assertSays(words.second) { time.inWords(is24Hour = false) }
        }
    }

    private fun assertSays(words: String, text: @Composable () -> String) = runComposeUiTest {
        setContent { Text(text()) }
        onNodeWithText(words).assertIsDisplayed()
    }
}
