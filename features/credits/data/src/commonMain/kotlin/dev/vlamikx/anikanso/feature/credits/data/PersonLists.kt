// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.credits.data

import dev.vlamikx.anikanso.core.database.CatalogueItem
import dev.vlamikx.anikanso.core.database.CataloguePage
import dev.vlamikx.anikanso.core.database.CharacterEdge
import dev.vlamikx.anikanso.core.database.EdgeMerge
import dev.vlamikx.anikanso.core.database.PagedMedia
import dev.vlamikx.anikanso.core.database.PagedPerson
import dev.vlamikx.anikanso.core.database.PlayedInEdge
import dev.vlamikx.anikanso.core.database.RolesEdge
import dev.vlamikx.anikanso.core.database.edgeFromJson
import dev.vlamikx.anikanso.core.database.edgeToJson
import dev.vlamikx.anikanso.core.database.toCard
import dev.vlamikx.anikanso.core.database.toStoredVoiceActor
import dev.vlamikx.anikanso.core.model.MediaTitle
import dev.vlamikx.anikanso.core.model.PersonKind
import dev.vlamikx.anikanso.feature.credits.domain.PersonMedia
import dev.vlamikx.anikanso.feature.credits.domain.PersonMedia.Part
import dev.vlamikx.anikanso.feature.credits.domain.PlayedCharacter

// How the lists of a person are stored, and read again.

internal fun FetchedPage<FetchedMedia>.toMediaPage(kind: PersonKind) = CataloguePage(
    items = items.map { CatalogueItem.Media(it.card, it.edge(kind)) },
    hasNextPage = hasNextPage,
    mergeEdges = JoinedRoles.takeIf { kind == PersonKind.STAFF },
)

private fun FetchedMedia.edge(kind: PersonKind): String? = when (kind) {
    PersonKind.CHARACTER ->
        edgeToJson(CharacterEdge.serializer(), CharacterEdge(role, voiceActor?.toStoredVoiceActor()))

    PersonKind.STAFF -> edgeToJson(RolesEdge.serializer(), RolesEdge(listOfNotNull(staffRole)))

    PersonKind.STUDIO -> null
}

/** A title has everything that someone did on it. AniList may give a role twice, when its list grew between two pages. */
private val JoinedRoles = EdgeMerge { kept, repeated ->
    edgeToJson(RolesEdge.serializer(), RolesEdge((rolesOf(kept) + rolesOf(repeated)).distinct()))
}

private fun rolesOf(edge: String?): List<String> = edgeFromJson(RolesEdge.serializer(), edge)?.roles.orEmpty()

/**
 * The titles are not in the `media` table, so nothing hides the adult ones once they are stored: they are left out
 * here, unless [showAdult]. A character is then listed with the next title they are in.
 */
internal fun FetchedPage<FetchedCharacter>.toCharacterPage(showAdult: Boolean) = CataloguePage(
    items = items.filter { showAdult || !it.isAdult }.map {
        val title = it.title?.run { PlayedInEdge(romaji, english, native) }
        CatalogueItem.Person(it.card, title?.let { edge -> edgeToJson(PlayedInEdge.serializer(), edge) })
    },
    hasNextPage = hasNextPage,
    mergeEdges = { kept, _ -> kept },
)

internal fun PagedMedia.toPersonMedia(kind: PersonKind) = PersonMedia(position, media.toCard(), part(kind))

private fun PagedMedia.part(kind: PersonKind): Part = when (kind) {
    PersonKind.CHARACTER -> edgeFromJson(CharacterEdge.serializer(), edge).let {
        Part.Character(it?.role, it?.voiceActor?.toCard())
    }

    PersonKind.STAFF -> Part.Staff(rolesOf(edge))

    PersonKind.STUDIO -> Part.Studio
}

internal fun PagedPerson.toPlayedCharacter() = PlayedCharacter(
    position = position,
    character = person.toCard(),
    title = edgeFromJson(PlayedInEdge.serializer(), edge)?.run { MediaTitle(romaji, english, native) },
)
