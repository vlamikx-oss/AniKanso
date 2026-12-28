// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.credits.data

import dev.vlamikx.anikanso.core.model.PersonDate
import dev.vlamikx.anikanso.feature.credits.domain.CharacterInfo
import kotlinx.serialization.Serializable

/** The Info of a character, as its snapshot keeps it. The name and the portrait are in the Catalogue's card. */
@Serializable
internal data class StoredCharacter(
    val alternativeNames: List<String> = emptyList(),
    val spoilerNames: List<String> = emptyList(),
    val favourites: Int? = null,
    val isFavouriteBlocked: Boolean = false,
    val birthYear: Int? = null,
    val birthMonth: Int? = null,
    val birthDay: Int? = null,
    val age: String? = null,
    val gender: String? = null,
    val bloodType: String? = null,
    val description: String? = null,
) {
    fun toInfo() = CharacterInfo(
        alternativeNames = alternativeNames,
        spoilerNames = spoilerNames,
        favourites = favourites,
        birthday = PersonDate(birthYear, birthMonth, birthDay).takeIf { it != PersonDate() },
        age = age,
        gender = gender,
        bloodType = bloodType,
        description = description,
    )
}
