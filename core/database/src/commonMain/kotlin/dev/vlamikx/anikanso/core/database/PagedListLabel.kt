// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.database

import dev.vlamikx.anikanso.core.model.VoiceActorLanguage

/**
 * Names a paged list by everything that decides what is in it, so that two screens which ask for the same list share
 * its pages, and two which don't never mix theirs. Such as `chart:ANIME:TRENDING|adult=0`.
 *
 * [base] says which list it is. [query] and [filters], by the name of each, narrow it down: one that is blank or empty
 * is left out, and neither the order nor the spelling they were given in matters. [voiceActors] is for a list that
 * shows voice actors.
 */
fun pagedListLabel(
    base: String,
    showAdult: Boolean,
    query: String = "",
    filters: Map<String, Collection<String>> = emptyMap(),
    voiceActors: VoiceActorLanguage? = null,
): String = buildString {
    append(base)
    val words = query.trim().replace(Whitespace, " ").lowercase()
    if (words.isNotEmpty()) append("|query=").append(words.escaped())
    filters.entries.sortedBy { it.key }.forEach { (name, values) ->
        if (values.isNotEmpty()) append("|$name=").append(values.distinct().sorted().joinToString(",") { it.escaped() })
    }
    append("|adult=").append(if (showAdult) 1 else 0)
    if (voiceActors != null) append("|va=").append(voiceActors.name)
}

private val Whitespace = Regex("\\s+")

/** Keeps what someone typed, or a tag's name, from reading as another part of the label. */
private fun String.escaped(): String = replace("%", "%25").replace("|", "%7C").replace(",", "%2C")
