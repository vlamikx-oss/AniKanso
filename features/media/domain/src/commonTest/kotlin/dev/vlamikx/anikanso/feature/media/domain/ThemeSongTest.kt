// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.media.domain

import kotlin.test.Test
import kotlin.test.assertEquals

/** The episodes an opening or ending plays in, from what AnimeThemes.moe has for each of its versions. */
class ThemeSongTest {

    @Test
    fun theEpisodesOfEveryVersionAreOneText() {
        val table = listOf(
            emptyList<String>() to null,
            listOf("") to null,
            listOf("13") to "13",
            listOf("1-25") to "1–25",
            listOf("1-12, 14-25") to "1–12, 14–25",
            listOf("2-") to "2–",
            listOf("1157-1162, 1164-") to "1157–1162, 1164–",
            // Ranges that follow each other, or overlap.
            listOf("1-26", "27-49", "50-58") to "1–58",
            listOf("26", "27", "28") to "26–28",
            listOf("1-47", "1000") to "1–47, 1000",
            listOf("17-", "1-16", "20") to "1–",
            // What isn't only numbers stays as it is.
            listOf("1-12", "SP-1", "1-12") to "1–12, SP–1",
            listOf("12-1") to "12–1",
            listOf("99999999999") to "99999999999",
        )
        for ((episodes, text) in table) assertEquals(text, mergedEpisodes(episodes), "$episodes")
    }
}
