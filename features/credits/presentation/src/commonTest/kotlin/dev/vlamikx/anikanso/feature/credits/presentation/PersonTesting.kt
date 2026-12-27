// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.credits.presentation

import dev.vlamikx.anikanso.core.model.CharacterRole
import dev.vlamikx.anikanso.core.model.MediaCard
import dev.vlamikx.anikanso.core.model.MediaCover
import dev.vlamikx.anikanso.core.model.MediaTitle
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.PersonCard
import dev.vlamikx.anikanso.core.model.PersonDate
import dev.vlamikx.anikanso.core.model.PersonImage
import dev.vlamikx.anikanso.core.model.PersonKind
import dev.vlamikx.anikanso.core.model.PersonName
import dev.vlamikx.anikanso.feature.credits.domain.PersonInfo
import dev.vlamikx.anikanso.feature.credits.domain.PersonMedia
import dev.vlamikx.anikanso.feature.credits.domain.PersonMedia.Part
import dev.vlamikx.anikanso.feature.credits.domain.PlayedCharacter

internal val testCharacter = PersonCard(
    kind = PersonKind.CHARACTER,
    id = 1,
    name = PersonName(first = "Mia", last = "Vale", native = "ミア"),
    image = PersonImage("medium", "large"),
)

internal val testInfo = PersonInfo(
    alternativeNames = listOf("Mimi", "Miss Vale"),
    spoilerNames = listOf("The Moon"),
    favourites = 23_417,
    birthday = PersonDate(month = 6, day = 26),
    age = "17-19",
    gender = "Female",
    bloodType = "B",
    description = "She keeps <span class='markdown_spoiler'><span>the moon</span></span>.",
)

/** The title at [position], with an id of its own. */
internal fun testTitle(position: Int) = PersonMedia(
    position = position,
    media = MediaCard(
        id = 100 + position,
        type = MediaType.ANIME,
        format = null,
        status = null,
        isAdult = false,
        title = MediaTitle("Title $position", null, null),
        cover = MediaCover(null, null, null, null),
        episodes = null,
        chapters = null,
        volumes = null,
        startYear = null,
        weightedScore = null,
        genres = emptyList(),
        nextAiringEpisode = null,
    ),
    part = Part.Character(CharacterRole.MAIN, PersonCard(PersonKind.STAFF, 9, PersonName(first = "Yui"))),
)

internal val testStaff = PersonCard(PersonKind.STAFF, 9, PersonName(first = "Yui", last = "Hoshi", native = "星 ゆい"))

/** The character at [position], with an id of their own. */
internal fun testPlayed(position: Int) = PlayedCharacter(
    position = position,
    character = PersonCard(PersonKind.CHARACTER, 200 + position, PersonName(first = "Role $position")),
    title = MediaTitle("Romaji $position", "English $position", null),
)
