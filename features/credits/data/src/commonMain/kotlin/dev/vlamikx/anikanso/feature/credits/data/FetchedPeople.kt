// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.credits.data

import dev.vlamikx.anikanso.core.network.toPersonCard
import dev.vlamikx.anikanso.feature.credits.data.graphql.CharacterQuery
import dev.vlamikx.anikanso.feature.credits.data.graphql.StaffQuery
import dev.vlamikx.anikanso.feature.credits.data.graphql.StudioQuery

internal fun CharacterQuery.Character.toPerson() = FetchedPerson(
    card = characterCardFields.toPersonCard(),
    info = StoredPerson(
        alternativeNames = name?.alternative.withoutBlanks(),
        spoilerNames = name?.alternativeSpoiler.withoutBlanks(),
        favourites = favourites,
        isFavouriteBlocked = isFavouriteBlocked,
        birthday = dateOfBirth?.run { storedDate(year, month, day) },
        age = age.orNullIfBlank(),
        gender = gender.orNullIfBlank(),
        bloodType = bloodType.orNullIfBlank(),
        description = description.orNullIfBlank(),
    ),
    media = media?.characterMediaPageFields.toPage(),
)

internal fun StaffQuery.Staff.toPerson() = FetchedPerson(
    card = staffCardFields.toPersonCard(),
    info = StoredPerson(
        alternativeNames = name?.alternative.withoutBlanks(),
        favourites = favourites,
        isFavouriteBlocked = isFavouriteBlocked,
        birthday = dateOfBirth?.run { storedDate(year, month, day) },
        age = age?.toString(),
        gender = gender.orNullIfBlank(),
        bloodType = bloodType.orNullIfBlank(),
        dateOfDeath = dateOfDeath?.run { storedDate(year, month, day) },
        yearsActive = yearsActive.orEmpty().filterNotNull(),
        homeTown = homeTown.orNullIfBlank(),
        occupations = primaryOccupations.withoutBlanks(),
        description = description.orNullIfBlank(),
    ),
    media = staffMedia?.staffMediaPageFields.toPage(),
    characters = characterMedia?.staffCharacterPageFields.toPage(),
)

internal fun StudioQuery.Studio.toPerson() = FetchedPerson(
    card = studioCardFields.toPersonCard(),
    info = StoredPerson(favourites = favourites),
    media = media?.studioMediaPageFields.toPage(),
)

private fun List<String?>?.withoutBlanks(): List<String> = orEmpty().mapNotNull { it.orNullIfBlank() }.distinct()

internal fun String?.orNullIfBlank(): String? = this?.trim()?.ifEmpty { null }
