// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.media.presentation

import androidx.compose.foundation.layout.Column
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.v2.runComposeUiTest
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.designsystem.theme.ColorSource
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.ScoreFormat
import dev.vlamikx.anikanso.feature.media.domain.MediaStats
import dev.vlamikx.anikanso.feature.media.domain.ScoreCount
import kotlin.test.Test

/** The rankings in our words, and what a screen reader hears of the two charts. */
@OptIn(ExperimentalTestApi::class)
class StatsCardTest {

    @Test
    fun theRankingsAreInOurWordsAndOpenNothing() = runComposeUiTest {
        show(testStats)

        onNode(hasText("Stats") and isHeading()).assertExists()
        for (words in listOf("#3 Highest rated all time", "#2 Most popular 2026", "#1 Most popular Fall 2026")) {
            onNodeWithText(words).assertExists().assertHasNoClickAction()
        }
    }

    @Test
    fun theChartsSayTheirValues() = runComposeUiTest {
        show(testStats)

        onNodeWithContentDescription("Status: Watching: 1,500 people\u00A0· 75%; Planning: 500 people\u00A0· 25%")
            .assertExists()
        onNodeWithContentDescription("Score: 80: 1 person; 100: 1,204 people").assertExists()
    }

    @Test
    fun aMangaIsRead() = runComposeUiTest {
        show(MediaStats(statuses = mapOf(MediaListStatus.CURRENT to 2)), MediaType.MANGA)

        onNodeWithContentDescription("Status: Reading: 2 people\u00A0· 100%").assertExists()
        // Nobody scored it.
        onNodeWithContentDescription("Score", substring = true).assertDoesNotExist()
    }

    @Test
    fun aScoreHasTheWordsOfItsFormat() {
        val spoken = mapOf(
            ScoreFormat.POINT_100 to "85: 7 people",
            ScoreFormat.POINT_10_DECIMAL to "8.5: 7 people",
            ScoreFormat.POINT_10 to "8: 7 people",
            ScoreFormat.POINT_5 to "4 stars: 7 people",
            ScoreFormat.POINT_3 to "Liked: 7 people",
        )
        val scores = mapOf(
            ScoreFormat.POINT_100 to 85.0,
            ScoreFormat.POINT_10_DECIMAL to 8.5,
            ScoreFormat.POINT_10 to 8.0,
            ScoreFormat.POINT_5 to 4.0,
            ScoreFormat.POINT_3 to 3.0,
        )
        for ((format, words) in spoken) {
            runComposeUiTest {
                show(MediaStats(scores = listOf(ScoreCount(scores.getValue(format), 7)), scoreFormat = format))
                onNodeWithContentDescription("Score: $words").assertExists()
            }
        }
    }

    @Test
    fun withoutAnythingThereIsNoCard() = runComposeUiTest {
        show(MediaStats())

        onNodeWithText("Stats").assertDoesNotExist()
    }

    private fun ComposeUiTest.show(stats: MediaStats, type: MediaType = MediaType.ANIME) = setContent {
        AniKansoTheme(colorSource = ColorSource.Vermilion) {
            Column { StatsCard(stats, type, showsPlaceholders = false) }
        }
    }
}
