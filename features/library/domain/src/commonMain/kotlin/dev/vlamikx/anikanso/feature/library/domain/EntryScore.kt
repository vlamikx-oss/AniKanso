// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.domain

import dev.vlamikx.anikanso.core.model.ScoreFormat
import dev.vlamikx.anikanso.core.model.rawScore
import dev.vlamikx.anikanso.core.model.shownScore
import kotlin.math.roundToInt

/** The score of a Library entry, and how the Viewer sees and changes it. */
data class EntryScore(
    /** Out of 100, whatever the [format]. 0 is unscored. */
    val raw: Int,
    /** The Viewer's Score format. */
    val format: ScoreFormat,
    /** The advanced scores, in the Viewer's order. Empty for a Viewer who doesn't score by section. */
    val sections: List<SectionScore> = emptyList(),
)

/** The score of one section, such as "Story". Its [value] is on the scale of the Viewer's Score format, and 0 is none. */
data class SectionScore(val name: String, val value: Double)

/**
 * This score once the Viewer picked [shown] in their format, or cleared it with null. Picking what it shows already
 * keeps it as it is: a 73 shown as 7 stays 73.
 */
fun EntryScore.picked(shown: Double?): EntryScore =
    if (shown == format.shownScore(raw)) this else copy(raw = format.rawScore(shown))

/**
 * This score with [value] for the section [name]. It becomes the mean of the sections that have a score, with one
 * decimal, or cut to a whole number when it is out of 100. It stays while no section has one.
 */
fun EntryScore.withSection(name: String, value: Double): EntryScore {
    val max = format.maxSectionScore ?: return this
    val changed = sections.map { if (it.name == name) it.copy(value = value.coerceIn(0.0, max)) else it.cappedAt(max) }
    if (changed == sections) return this

    val scored = changed.map { it.value }.filter { it > 0 }
    return copy(raw = if (scored.isEmpty()) raw else format.rawScore(format.mean(scored)), sections = changed)
}

/**
 * The scores of an entry's sections: the [stored] ones, or none yet for each of [listSections], which are those of the
 * Viewer's anime list. A format other than out of 100 or out of 10 with tenths has no sections.
 */
fun sectionScores(stored: Map<String, Double>, listSections: List<String>, format: ScoreFormat): List<SectionScore> {
    val max = format.maxSectionScore ?: return emptyList()
    val scores = stored.ifEmpty { listSections.associateWith { 0.0 } }
    return scores.map { (name, value) -> SectionScore(name, value).cappedAt(max) }
}

/** A score that was given in another format may be more than this one has. */
private fun SectionScore.cappedAt(max: Double) = copy(value = value.coerceAtMost(max))

private val ScoreFormat.maxSectionScore: Double?
    get() = when (this) {
        ScoreFormat.POINT_100 -> 100.0
        ScoreFormat.POINT_10_DECIMAL -> 10.0
        ScoreFormat.POINT_10, ScoreFormat.POINT_5, ScoreFormat.POINT_3 -> null
    }

private fun ScoreFormat.mean(scores: List<Double>): Double {
    if (this == ScoreFormat.POINT_100) return scores.average().toInt().toDouble()
    // In whole tenths: a sum of decimals can fall just short of the half that rounds up.
    val tenths = scores.sumOf { (it * TENTHS).roundToInt() }
    return (tenths / scores.size.toDouble()).roundToInt() / TENTHS.toDouble()
}

private const val TENTHS = 10
