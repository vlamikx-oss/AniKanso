// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.profile.presentation

import dev.vlamikx.anikanso.feature.profile.domain.StatsGroup
import dev.vlamikx.anikanso.feature.profile.domain.StatsPerson
import dev.vlamikx.anikanso.feature.profile.domain.StatsStudio
import dev.vlamikx.anikanso.feature.profile.domain.StatsTag
import dev.vlamikx.anikanso.feature.profile.domain.TypeStats

/** These Stats with invented genres, tags, people and studios. */
internal fun TypeStats.withLists() = copy(
    genres = groups("Comedy", "Slice of Life", "Drama", "Adventure", "Mystery", "Sports", "Music", "Mecha"),
    tags = groups("Iyashikei", "Travel", "Ensemble Cast", "Tragedy", "School Club", "Youkai", "Band") { id, name ->
        StatsTag(id, name, isAdult = false)
    },
    staff = groups(
        "Minato Shiosaki",
        "Isolde Quillfeather-Montgomery of the Northern Lighthouse",
        "Orochi",
        "Kanade Yukishiro",
        "Haruto Asagiri",
        "Mei Tsukumo",
    ) { id, name ->
        // Never loaded: a preview has no network, and the screenshot test draws a picture of its own instead.
        StatsPerson(id, name, image = "https://example.com/person.png".takeUnless { name == "Orochi" })
    },
    voiceActors = groups("Akari Hoshikawa", "Ren Kurosawa", "Sora Minazuki", "Chihiro Amane") { id, name ->
        StatsPerson(id, name, image = "https://example.com/person.png")
    },
    studios = groups("Studio Paperlantern", "Tidepool Works", "Kumo Pictures", "Ninth Bell") { id, name ->
        StatsStudio(id, name)
    },
)

private fun groups(vararg names: String): List<StatsGroup<String>> = groups(*names) { _, name -> name }

/** Groups with ever fewer titles. Nobody has scored or watched anything of the last one yet. */
private fun <Key> groups(vararg names: String, keyOf: (id: Int, name: String) -> Key): List<StatsGroup<Key>> =
    names.mapIndexed { index, name ->
        val left = names.lastIndex - index
        StatsGroup(
            key = keyOf(index + 1, name),
            titles = 1 + left * TITLES_FEWER,
            meanScore = if (left == 0) 0.0 else LOWEST_MEAN + index * MEAN_STEP % MEAN_RANGE,
            amount = left * AMOUNT_FEWER,
        )
    }

private const val TITLES_FEWER = 2
private const val LOWEST_MEAN = 64.0
private const val MEAN_STEP = 11
private const val MEAN_RANGE = 30
private const val AMOUNT_FEWER = 1_260
