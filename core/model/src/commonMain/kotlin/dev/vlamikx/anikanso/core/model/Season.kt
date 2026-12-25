// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.model

/** A quarter of the anime year, as AniList files anime: [season] of [year]. */
data class Season(val season: MediaSeason, val year: Int) {

    /** The Season after this one: after fall comes the next year's winter. */
    fun next(): Season = when (season) {
        MediaSeason.FALL -> Season(MediaSeason.WINTER, year + 1)
        else -> Season(MediaSeason.entries[season.ordinal + 1], year)
    }

    /** The Season before this one: before winter comes the last year's fall. */
    fun previous(): Season = when (season) {
        MediaSeason.WINTER -> Season(MediaSeason.FALL, year - 1)
        else -> Season(MediaSeason.entries[season.ordinal - 1], year)
    }

    companion object {
        /** The Season that [month] of [year] is in, January being 1: winter is January to March, and so on. */
        fun of(year: Int, month: Int): Season = Season(MediaSeason.entries[(month - 1) / MONTHS], year)

        private const val MONTHS = 3
    }
}
