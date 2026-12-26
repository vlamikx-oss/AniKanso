// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.model

import kotlin.test.Test
import kotlin.test.assertEquals

class SeasonTest {

    private data class Case(val month: Int, val current: Season, val next: Season)

    @Test
    fun everyMonthHasItsSeasonAndTheNextOne() {
        val winter = Season(MediaSeason.WINTER, 2026)
        val spring = Season(MediaSeason.SPRING, 2026)
        val summer = Season(MediaSeason.SUMMER, 2026)
        val fall = Season(MediaSeason.FALL, 2026)
        val cases = listOf(
            Case(month = 1, winter, spring),
            Case(month = 2, winter, spring),
            Case(month = 3, winter, spring),
            Case(month = 4, spring, summer),
            Case(month = 5, spring, summer),
            Case(month = 6, spring, summer),
            Case(month = 7, summer, fall),
            Case(month = 8, summer, fall),
            Case(month = 9, summer, fall),
            Case(month = 10, fall, Season(MediaSeason.WINTER, 2027)),
            Case(month = 11, fall, Season(MediaSeason.WINTER, 2027)),
            Case(month = 12, fall, Season(MediaSeason.WINTER, 2027)),
        )

        for (case in cases) {
            val season = Season.of(year = 2026, month = case.month)
            assertEquals(case.current, season, "$case")
            assertEquals(case.next, season.next(), "$case")
            assertEquals(season, season.next().previous(), "$case")
        }
    }
}
