// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.credits.data

import dev.vlamikx.anikanso.core.model.PersonCard
import dev.vlamikx.anikanso.core.model.nameIn
import dev.vlamikx.anikanso.core.sample.SampleData

// What the sample says of a person, all of it from their id.

/** Every second one has everything, and the others what AniList knows of most. */
internal fun PersonCard.characterInfo(): StoredPerson {
    val isKnown = place % 2 == 0
    return StoredPerson(
        alternativeNames = if (isKnown) listOf("Keeper of the Lamp", "Number $place") else emptyList(),
        spoilerNames = if (isKnown) listOf("The Moon") else emptyList(),
        favourites = favourites(),
        // Of most characters, AniList knows no year.
        birthday = birthday(birthYear = null),
        age = if (isKnown) "${YOUNGEST + place % AGES}" else null,
        gender = gender(),
        bloodType = bloodType().takeIf { isKnown },
        description = characterDescription(isKnown),
    )
}

/** The same of a staff member, whose age is that in the [year] of the sample. */
internal fun PersonCard.staffInfo(year: Int): StoredPerson {
    val isKnown = place % 2 == 0
    val birthYear = FIRST_BIRTH_YEAR + place
    // One of them is no longer alive.
    val lastYear = (birthYear + LIFETIME).takeIf { place == DECEASED }
    return StoredPerson(
        alternativeNames = if (isKnown) listOf("The Voice of the Pier") else emptyList(),
        favourites = favourites(),
        birthday = birthday(birthYear),
        age = if (isKnown) "${lastYear?.let { LIFETIME } ?: (year - birthYear)}" else null,
        gender = gender(),
        bloodType = bloodType().takeIf { isKnown },
        dateOfDeath = lastYear?.let { StoredDate(it, month = 11, day = 3) },
        yearsActive = if (isKnown) listOfNotNull(birthYear + YOUNGEST, lastYear) else emptyList(),
        homeTown = "Lantern Bay, Sample Prefecture, Japan".takeIf { isKnown },
        occupations = if (isKnown) listOf("Voice Actor", "Director") else listOf("Animator"),
        description = "<p><strong>Agency:</strong> The Pier Company</p>\n<p>${nameIn(language = null)} started out " +
            "with letters that nobody comes for, and has <em>never</em> missed a ferry. " +
            "<a href='https://example.com/pier'>Website</a></p>",
    )
}

private val PersonCard.place: Int get() = id % SampleData.FIRST_ID

internal fun PersonCard.favourites() = MOST_FAVOURITES / (place + 1)

private fun PersonCard.birthday(birthYear: Int?) =
    StoredDate(birthYear, month = place % MONTHS + 1, day = place % LATEST_DAY + 1)

private fun PersonCard.gender() = listOf("Female", "Male", "Non-binary")[place % GENDERS]

private fun PersonCard.bloodType() = listOf("A", "B", "O", "AB")[place % BLOOD_TYPES]

private fun PersonCard.characterDescription(isLong: Boolean): String {
    val start =
        "<p><strong>Occupation:</strong> Invented<br />\n<strong>Hobbies:</strong> Letters, long walks</p>" +
            "\n<p>${nameIn(language = null)} has never been seen, and <em>everybody</em> has an opinion on them.</p>"
    if (!isLong) return start
    return "$start\n<p>Some say that they lit the lamp at the end of the pier. In " +
        "<a href='https://anilist.co/anime/${SampleData.FIRST_ID}/A-Slug'>the last chapter</a>, " +
        "<span class='markdown_spoiler'><span>they turn out to be the moon</span></span>, as " +
        "<a href='https://example.com/moon'>the keeper</a> knew all along.</p>"
}

private const val MOST_FAVOURITES = 23_400
private const val MONTHS = 12
private const val LATEST_DAY = 28
private const val YOUNGEST = 14
private const val AGES = 30
private const val GENDERS = 3
private const val BLOOD_TYPES = 4

/** Whose place among the staff has a date of death. */
private const val DECEASED = 4
private const val FIRST_BIRTH_YEAR = 1950
private const val LIFETIME = 63
