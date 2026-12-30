// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.credits.data

import dev.vlamikx.anikanso.core.model.PersonDate
import dev.vlamikx.anikanso.feature.credits.domain.PersonInfo
import dev.vlamikx.anikanso.feature.credits.domain.YearsActive
import kotlinx.serialization.Serializable

/** The Info of a person, as its snapshot keeps it. The name and the portrait are in the Catalogue's card. */
@Serializable
internal data class StoredPerson(
    val alternativeNames: List<String> = emptyList(),
    val spoilerNames: List<String> = emptyList(),
    val favourites: Int? = null,
    val isFavouriteBlocked: Boolean = false,
    val birthday: StoredDate? = null,
    val age: String? = null,
    val gender: String? = null,
    val bloodType: String? = null,
    val dateOfDeath: StoredDate? = null,
    /** The first year, and the last one if they no longer work. */
    val yearsActive: List<Int> = emptyList(),
    val homeTown: String? = null,
    val occupations: List<String> = emptyList(),
    val description: String? = null,
) {
    fun toInfo() = PersonInfo(
        alternativeNames = alternativeNames,
        spoilerNames = spoilerNames,
        favourites = favourites,
        isFavouriteBlocked = isFavouriteBlocked,
        birthday = birthday?.toDate(),
        age = age,
        gender = gender,
        bloodType = bloodType,
        dateOfDeath = dateOfDeath?.toDate(),
        yearsActive = yearsActive.firstOrNull()?.let { YearsActive(it, yearsActive.getOrNull(1)) },
        homeTown = homeTown,
        occupations = occupations,
        description = description,
    )
}

/** A day of which any part may be unknown, but not all. */
@Serializable
internal data class StoredDate(val year: Int? = null, val month: Int? = null, val day: Int? = null) {
    fun toDate() = PersonDate(year, month, day)
}

/** The date of these parts, or null when there are none. */
internal fun storedDate(year: Int?, month: Int?, day: Int?): StoredDate? =
    StoredDate(year, month, day).takeIf { it != StoredDate() }
