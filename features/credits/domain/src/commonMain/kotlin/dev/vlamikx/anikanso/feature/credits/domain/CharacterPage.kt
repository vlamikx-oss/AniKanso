// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.credits.domain

import dev.vlamikx.anikanso.core.common.Cached
import dev.vlamikx.anikanso.core.model.CharacterRole
import dev.vlamikx.anikanso.core.model.MediaCard
import dev.vlamikx.anikanso.core.model.PersonCard
import dev.vlamikx.anikanso.core.model.PersonDate
import dev.vlamikx.anikanso.core.model.StaffNameLanguage
import dev.vlamikx.anikanso.core.model.TitleLanguage

/**
 * What the device has of a character's page. The [character] alone may come from any list that had it. The [info] and the
 * titles arrive together, and [whole] says how that goes: it has content once all of it is there.
 */
data class CharacterPage(
    val character: PersonCard?,
    val info: CharacterInfo?,
    val whole: Cached<Unit>,
    val nameLanguage: StaffNameLanguage?,
    val titleLanguage: TitleLanguage?,
)

/** What AniList knows of a character. A part that it doesn't know is null or empty, and never blank. */
data class CharacterInfo(
    val alternativeNames: List<String> = emptyList(),
    /** Names that give something of a story away. */
    val spoilerNames: List<String> = emptyList(),
    /** How many people have it among their Favourites. */
    val favourites: Int? = null,
    val birthday: PersonDate? = null,
    /** In AniList's words, such as "17-19". */
    val age: String? = null,
    val gender: String? = null,
    val bloodType: String? = null,
    /** In AniList's HTML. */
    val description: String? = null,
)

/** A title that the character is in, at its [position] in the list, with who speaks them there. */
data class CharacterMedia(
    val position: Int,
    val media: MediaCard,
    val role: CharacterRole?,
    val voiceActor: PersonCard?,
)
