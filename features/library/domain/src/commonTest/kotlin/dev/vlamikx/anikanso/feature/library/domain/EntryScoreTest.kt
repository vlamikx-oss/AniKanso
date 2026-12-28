// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.domain

import dev.vlamikx.anikanso.core.model.ScoreFormat
import dev.vlamikx.anikanso.core.model.ScoreFormat.POINT_10
import dev.vlamikx.anikanso.core.model.ScoreFormat.POINT_100
import dev.vlamikx.anikanso.core.model.ScoreFormat.POINT_10_DECIMAL
import dev.vlamikx.anikanso.core.model.ScoreFormat.POINT_3
import dev.vlamikx.anikanso.core.model.ScoreFormat.POINT_5
import kotlin.test.Test
import kotlin.test.assertEquals

/** What a picked score and a section's score make of an entry's score, a table for each. */
class EntryScoreTest {

    private data class Pick(val format: ScoreFormat, val raw: Int, val shown: Double?, val stored: Int)

    /** The scores of the sections, of which the first gets [value], and the raw score that comes of it. */
    private data class Mean(val format: ScoreFormat, val before: List<Double>, val value: Double, val raw: Int)

    @Test
    fun aScoreIsRewrittenOnlyWhenItShowsAsAnotherOne() {
        val picks = listOf(
            Pick(POINT_10, raw = 73, shown = 7.0, stored = 73),
            Pick(POINT_10, raw = 73, shown = 8.0, stored = 80),
            Pick(POINT_10, raw = 5, shown = 1.0, stored = 10),
            Pick(POINT_5, raw = 75, shown = 4.0, stored = 75),
            Pick(POINT_5, raw = 75, shown = 3.0, stored = 50),
            Pick(POINT_3, raw = 73, shown = 3.0, stored = 73),
            Pick(POINT_3, raw = 73, shown = 2.0, stored = 60),
            Pick(POINT_10_DECIMAL, raw = 73, shown = 7.4, stored = 74),
            Pick(POINT_100, raw = 73, shown = 74.0, stored = 74),
            // Clearing it, which every control can.
            Pick(POINT_10, raw = 73, shown = null, stored = 0),
            Pick(POINT_10, raw = 5, shown = null, stored = 0),
            Pick(POINT_100, raw = 73, shown = 0.0, stored = 0),
            Pick(POINT_10, raw = 0, shown = null, stored = 0),
        )
        for (pick in picks) {
            assertEquals(pick.stored, EntryScore(pick.raw, pick.format).picked(pick.shown).raw, "$pick")
        }
    }

    @Test
    fun aSectionSetsTheScoreToTheMeanOfThoseThatHaveOne() {
        val means = listOf(
            Mean(POINT_10_DECIMAL, listOf(0.0, 0.0), 8.5, raw = 85),
            Mean(POINT_10_DECIMAL, listOf(0.0, 7.0, 0.0), 8.5, raw = 78),
            Mean(POINT_10_DECIMAL, listOf(0.0, 8.4, 8.4), 8.5, raw = 84),
            Mean(POINT_10_DECIMAL, listOf(9.0, 7.0), 0.0, raw = 70),
            Mean(POINT_100, listOf(0.0, 70.0, 0.0), 85.0, raw = 77),
            Mean(POINT_100, listOf(0.0, 100.0, 100.0), 99.0, raw = 99),
            // No section has a score any more, which leaves the entry's own.
            Mean(POINT_10_DECIMAL, listOf(9.0, 0.0), 0.0, raw = START_RAW),
            Mean(POINT_100, listOf(90.0), 0.0, raw = START_RAW),
            // Never more than the format has, whatever was typed or stored.
            Mean(POINT_10_DECIMAL, listOf(0.0, 0.0), 11.0, raw = 100),
            Mean(POINT_10_DECIMAL, listOf(0.0, 85.0), 5.0, raw = 75),
            Mean(POINT_100, listOf(0.0), 400.0, raw = 100),
        )
        for (mean in means) {
            val sections = mean.before.mapIndexed { index, value -> SectionScore("Section $index", value) }
            val score = EntryScore(START_RAW, mean.format, sections).withSection("Section 0", mean.value)
            assertEquals(mean.raw, score.raw, "$mean")
        }
    }

    @Test
    fun aSectionsScoreIsStoredAsPickedAndTheOthersStay() {
        val score =
            EntryScore(raw = 73, POINT_10_DECIMAL, listOf(SectionScore("Story", 8.0), SectionScore("Audio", 6.5)))

        assertEquals(
            listOf(SectionScore("Story", 8.0), SectionScore("Audio", 7.2)),
            score.withSection("Audio", 7.2).sections,
        )
        // Neither changes anything, not even a score that isn't the mean.
        assertEquals(score, score.withSection("Audio", 6.5))
        assertEquals(score, score.withSection("Visuals", 9.0))
    }

    @Test
    fun theSectionsAreTheEntrysElseTheAnimeLists() {
        val stored = mapOf("Plot" to 8.5, "Audio" to 0.0)
        val lists = listOf("Story", "Visuals")

        fun sections(stored: Map<String, Double>, format: ScoreFormat = POINT_10_DECIMAL) =
            sectionScores(stored, lists, format).map { it.name to it.value }

        assertEquals(stored.toList(), sections(stored))
        assertEquals(listOf("Story" to 0.0, "Visuals" to 0.0), sections(emptyMap()))
        assertEquals(stored.toList(), sections(stored, POINT_100))
        assertEquals(listOf("Plot" to 10.0), sections(mapOf("Plot" to 85.0)))
        // The other formats have no scores for sections.
        for (format in listOf(POINT_10, POINT_5, POINT_3)) assertEquals(emptyList(), sections(stored, format))
    }

    private companion object {
        /** The score before a section's changes. */
        const val START_RAW = 42
    }
}
