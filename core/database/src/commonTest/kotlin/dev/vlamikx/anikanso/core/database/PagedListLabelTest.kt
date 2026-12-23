// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.database

import dev.vlamikx.anikanso.core.model.VoiceActorLanguage
import kotlin.test.Test
import kotlin.test.assertEquals

class PagedListLabelTest {

    @Test
    fun aLabelHasOnePartForEachThingThatDecidesWhatIsInTheList() {
        val cases = listOf(
            pagedListLabel("chart:ANIME:TRENDING", showAdult = false) to "chart:ANIME:TRENDING|adult=0",
            pagedListLabel("chart:ANIME:TRENDING", showAdult = true) to "chart:ANIME:TRENDING|adult=1",
            pagedListLabel("media:1:characters", showAdult = false, voiceActors = VoiceActorLanguage.JAPANESE) to
                "media:1:characters|adult=0|va=JAPANESE",
            // The filters are in one order, and so are the values of each.
            search(filters = mapOf("sort" to listOf("SCORE_DESC"), "format" to listOf("TV", "MOVIE"))) to
                "search:ANIME|format=MOVIE,TV|sort=SCORE_DESC|adult=0",
            search(filters = mapOf("format" to listOf("MOVIE", "TV", "TV"), "sort" to listOf("SCORE_DESC"))) to
                "search:ANIME|format=MOVIE,TV|sort=SCORE_DESC|adult=0",
            // What isn't set is left out.
            search(filters = mapOf("format" to emptyList())) to "search:ANIME|adult=0",
            search(query = "  ") to "search:ANIME|adult=0",
            // One query, however it was typed.
            search(query = " Cowboy \t BEBOP ") to "search:ANIME|query=cowboy bebop|adult=0",
            search(query = "bebop", filters = mapOf("format" to listOf("TV"))) to
                "search:ANIME|query=bebop|format=TV|adult=0",
            // Typed text can't pass for a filter, nor one value for two.
            search(query = "a|adult=1") to "search:ANIME|query=a%7Cadult=1|adult=0",
            search(query = "100%7C") to "search:ANIME|query=100%257c|adult=0",
            search(filters = mapOf("tag" to listOf("A, B"))) to "search:ANIME|tag=A%2C B|adult=0",
        )

        for ((label, expected) in cases) assertEquals(expected, label)
    }

    private fun search(query: String = "", filters: Map<String, List<String>> = emptyMap()) =
        pagedListLabel("search:ANIME", showAdult = false, query = query, filters = filters)
}
