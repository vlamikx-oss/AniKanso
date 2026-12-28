// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.media.domain

import dev.vlamikx.anikanso.core.model.ScoreFormat
import kotlin.test.Test
import kotlin.test.assertEquals

/** AniList's ten raw scores in each Score format. */
class ScoreCountTest {

    /** Powers of two, so that a sum tells what is in it. */
    private val raw = mapOf(
        100 to 512, 90 to 256, 80 to 128, 70 to 64, 60 to 32, 50 to 16, 40 to 8, 30 to 4, 20 to 2, 10 to 1,
    )

    @Test
    fun eachFormatCountsWhatShowsAsOneScoreTogether() {
        val shown = mapOf(
            ScoreFormat.POINT_100 to listOf(
                10.0 to 1, 20.0 to 2, 30.0 to 4, 40.0 to 8, 50.0 to 16,
                60.0 to 32, 70.0 to 64, 80.0 to 128, 90.0 to 256, 100.0 to 512,
            ),
            ScoreFormat.POINT_10_DECIMAL to listOf(
                1.0 to 1, 2.0 to 2, 3.0 to 4, 4.0 to 8, 5.0 to 16,
                6.0 to 32, 7.0 to 64, 8.0 to 128, 9.0 to 256, 10.0 to 512,
            ),
            ScoreFormat.POINT_10 to listOf(
                1.0 to 1, 2.0 to 2, 3.0 to 4, 4.0 to 8, 5.0 to 16,
                6.0 to 32, 7.0 to 64, 8.0 to 128, 9.0 to 256, 10.0 to 512,
            ),
            // The second star is from 30, and then one more every 20.
            ScoreFormat.POINT_5 to listOf(1.0 to 3, 2.0 to 12, 3.0 to 48, 4.0 to 192, 5.0 to 768),
            // Average is from 36, and liked from 61.
            ScoreFormat.POINT_3 to listOf(1.0 to 7, 2.0 to 56, 3.0 to 960),
        )
        assertEquals(ScoreFormat.entries.toSet(), shown.keys)
        for ((format, scores) in shown) {
            assertEquals(
                scores,
                raw.shownIn(format).map {
                    it.score to it.count
                },
                "$format",
            )
        }
    }

    @Test
    fun aScoreThatNobodyGaveIsLeftOut() {
        val some = mapOf(80 to 0, 90 to 3, 100 to 0)

        assertEquals(listOf(ScoreCount(9.0, 3)), some.shownIn(ScoreFormat.POINT_10))
        assertEquals(emptyList(), mapOf(80 to 0).shownIn(ScoreFormat.POINT_3))
        // It would be no score at all.
        assertEquals(emptyList(), mapOf(0 to 5).shownIn(ScoreFormat.POINT_100))
    }
}
