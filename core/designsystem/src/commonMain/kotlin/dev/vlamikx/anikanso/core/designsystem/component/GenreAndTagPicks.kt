// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.designsystem.component

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.saveable.listSaver
import kotlinx.collections.immutable.ImmutableList

/** What a [GenreAndTagPicker] offers, by English name and in this order. */
@Immutable
data class GenreAndTagOptions(val genres: ImmutableList<String>, val tags: ImmutableList<TagGroup>)

/** The [tags] of one category. The [name] is its heading, or empty for none. */
@Immutable
data class TagGroup(val name: String, val tags: ImmutableList<String>)

/** What is picked of the genres, or of the tags: the names to include and the ones to exclude. No name is in both. */
@Immutable
data class Picks(val included: Set<String> = emptySet(), val excluded: Set<String> = emptySet()) {

    val isEmpty: Boolean get() = included.isEmpty() && excluded.isEmpty()

    /** What a click on [name] makes of these: it goes from off to included, to excluded, and to off again. */
    fun cycle(name: String): Picks = when (name) {
        in included -> Picks(included - name, excluded + name)
        in excluded -> Picks(included, excluded - name)
        else -> Picks(included + name, excluded)
    }

    internal companion object {
        /** Keeps them while Android recreates the screen. */
        val Saver = listSaver<Picks, List<String>>(
            save = { listOf(it.included.toList(), it.excluded.toList()) },
            restore = { (included, excluded) -> Picks(included.toSet(), excluded.toSet()) },
        )
    }
}
