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
import dev.vlamikx.anikanso.feature.credits.domain.CharacterInfo
import dev.vlamikx.anikanso.feature.credits.domain.CharacterMedia

internal val testCharacter = PersonCard(
    kind = PersonKind.CHARACTER,
    id = 1,
    name = PersonName(first = "Mia", last = "Vale", native = "ミア"),
    image = PersonImage("medium", "large"),
)

internal val testInfo = CharacterInfo(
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
internal fun testTitle(position: Int) = CharacterMedia(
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
    role = CharacterRole.MAIN,
    voiceActor = PersonCard(PersonKind.STAFF, 9, PersonName(first = "Yui")),
)
