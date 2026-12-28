// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.credits.data

import dev.vlamikx.anikanso.core.model.MediaTitle
import dev.vlamikx.anikanso.core.network.toMediaCard
import dev.vlamikx.anikanso.core.network.toModel
import dev.vlamikx.anikanso.core.network.toPersonCard
import dev.vlamikx.anikanso.feature.credits.data.graphql.fragment.CharacterMediaPageFields
import dev.vlamikx.anikanso.feature.credits.data.graphql.fragment.StaffCharacterPageFields
import dev.vlamikx.anikanso.feature.credits.data.graphql.fragment.StaffMediaPageFields
import dev.vlamikx.anikanso.feature.credits.data.graphql.fragment.StudioMediaPageFields

// The pages leave out the media of a type that the app doesn't know.

internal fun CharacterMediaPageFields?.toPage() = FetchedPage(
    items = this?.edges.orEmpty().mapNotNull { it?.toMedia() },
    hasNextPage = this?.pageInfo?.hasNextPage ?: false,
)

private fun CharacterMediaPageFields.Edge.toMedia(): FetchedMedia? = node?.mediaCardFields?.toMediaCard()?.let { card ->
    FetchedMedia(
        card = card,
        role = characterRole.toModel(),
        voiceActor = voiceActors.orEmpty().firstNotNullOfOrNull { it?.staffCardFields?.toPersonCard() },
    )
}

internal fun StaffMediaPageFields?.toPage() = FetchedPage(
    items = this?.edges.orEmpty().mapNotNull { edge ->
        val card = edge?.node?.mediaCardFields?.toMediaCard()
        card?.let { FetchedMedia(it, staffRole = edge.staffRole.orNullIfBlank()) }
    },
    hasNextPage = this?.pageInfo?.hasNextPage ?: false,
)

internal fun StaffCharacterPageFields?.toPage() = FetchedPage(
    items = this?.edges.orEmpty().flatMap { it?.toCharacters().orEmpty() },
    hasNextPage = this?.pageInfo?.hasNextPage ?: false,
)

private fun StaffCharacterPageFields.Edge.toCharacters(): List<FetchedCharacter> =
    characters.orEmpty().filterNotNull().map { character ->
        FetchedCharacter(
            card = character.characterCardFields.toPersonCard(),
            title = node?.title?.run { MediaTitle(romaji, english, native) },
            // As with a card: one that AniList doesn't tell stays hidden.
            isAdult = node?.isAdult ?: true,
        )
    }

internal fun StudioMediaPageFields?.toPage() = FetchedPage(
    items = this?.nodes.orEmpty().mapNotNull { node -> node?.mediaCardFields?.toMediaCard()?.let { FetchedMedia(it) } },
    hasNextPage = this?.pageInfo?.hasNextPage ?: false,
)
