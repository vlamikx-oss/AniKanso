// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.credits.domain

import dev.vlamikx.anikanso.core.common.Cached
import dev.vlamikx.anikanso.core.model.CharacterRole
import dev.vlamikx.anikanso.core.model.MediaCard
import dev.vlamikx.anikanso.core.model.MediaTitle
import dev.vlamikx.anikanso.core.model.PersonCard
import dev.vlamikx.anikanso.core.model.PersonDate
import dev.vlamikx.anikanso.core.model.StaffNameLanguage
import dev.vlamikx.anikanso.core.model.TitleLanguage

/**
 * What the device has of the page of a character, a staff member or a studio. The [person] alone may come from any list
 * that had them. The [info] and the lists arrive together, and [whole] says how that goes: it has content once all of
 * it is there.
 */
data class PersonPage(
    val person: PersonCard?,
    val info: PersonInfo?,
    val whole: Cached<Unit>,
    val nameLanguage: StaffNameLanguage?,
    val titleLanguage: TitleLanguage?,
    /** Whether there are characters that they play, or further pages may have some. Only a staff member can. */
    val hasCharacters: Boolean = false,
)

/**
 * What AniList knows of a person. A part that it doesn't know is null or empty, and never blank. So is one that their
 * kind doesn't have: of a studio there are only the [favourites], and only staff have a [dateOfDeath], [yearsActive], a
 * [homeTown] and [occupations].
 */
data class PersonInfo(
    val alternativeNames: List<String> = emptyList(),
    /** Names of a character that give something of a story away. */
    val spoilerNames: List<String> = emptyList(),
    /** How many people have it among their Favourites. */
    val favourites: Int? = null,
    /** Whether AniList lets nobody make it a Favourite. Never of a studio. */
    val isFavouriteBlocked: Boolean = false,
    val birthday: PersonDate? = null,
    /** In AniList's words, such as "17-19". */
    val age: String? = null,
    val gender: String? = null,
    val bloodType: String? = null,
    val dateOfDeath: PersonDate? = null,
    val yearsActive: YearsActive? = null,
    val homeTown: String? = null,
    /** In AniList's words, such as "Voice Actor". */
    val occupations: List<String> = emptyList(),
    /** In AniList's HTML. */
    val description: String? = null,
)

/** The years someone has worked, up to now without an [end]. */
data class YearsActive(val start: Int, val end: Int? = null)

/** A title of a person's, at its [position] in the list. */
data class PersonMedia(val position: Int, val media: MediaCard, val part: Part) {

    /** What the person has to do with the title. */
    sealed interface Part {
        /** The character's role, with who speaks them there. */
        data class Character(val role: CharacterRole?, val voiceActor: PersonCard?) : Part

        /** Everything the staff member did there, in AniList's words. */
        data class Staff(val roles: List<String>) : Part

        /** The studio made it. */
        data object Studio : Part
    }
}

/** A [character] that a staff member plays, at their [position] in the list, and the newest [title] they do so in. */
data class PlayedCharacter(val position: Int, val character: PersonCard, val title: MediaTitle?)
