// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.database

import dev.vlamikx.anikanso.core.model.CharacterRole
import dev.vlamikx.anikanso.core.model.MediaRelation
import dev.vlamikx.anikanso.core.model.PersonCard
import dev.vlamikx.anikanso.core.model.PersonImage
import dev.vlamikx.anikanso.core.model.PersonKind
import dev.vlamikx.anikanso.core.model.PersonName
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/** What belongs to a character's place among those of a media. Its voice actor is one of the list's language. */
@Serializable
data class CharacterEdge(val role: CharacterRole?, val voiceActor: StoredVoiceActor?)

/** What a staff member did, in AniList's words. */
@Serializable
data class StaffEdge(val role: String?)

/** Everything a staff member did on a media, in AniList's words. */
@Serializable
data class RolesEdge(val roles: List<String>)

/** The title that a character of a staff member's is in, as AniList writes it in each language. */
@Serializable
data class PlayedInEdge(val romaji: String?, val english: String?, val native: String?)

/** What a media is to the one whose relations are listed. */
@Serializable
data class RelationEdge(val relation: MediaRelation)

/** How AniList's users voted for a media as the Recommendation of another one. */
@Serializable
data class RecommendationEdge(val rating: Int)

/** The card of a staff member, kept with the character they speak. */
@Serializable
data class StoredVoiceActor(
    val id: Int,
    val nameFirst: String? = null,
    val nameMiddle: String? = null,
    val nameLast: String? = null,
    val nameFull: String? = null,
    val nameNative: String? = null,
    val imageMedium: String? = null,
    val imageLarge: String? = null,
) {
    fun toCard(): PersonCard = PersonCard(
        kind = PersonKind.STAFF,
        id = id,
        name = PersonName(nameFirst, nameMiddle, nameLast, nameFull, nameNative),
        image = if (imageMedium == null && imageLarge == null) null else PersonImage(imageMedium, imageLarge),
    )
}

fun PersonCard.toStoredVoiceActor(): StoredVoiceActor = StoredVoiceActor(
    id = id,
    nameFirst = name.first,
    nameMiddle = name.middle,
    nameLast = name.last,
    nameFull = name.full,
    nameNative = name.native,
    imageMedium = image?.medium,
    imageLarge = image?.large,
)

/** [edge] as a [CatalogueItem] keeps it. */
fun <T> edgeToJson(serializer: KSerializer<T>, edge: T): String = EdgeJson.encodeToString(serializer, edge)

/** The edge of this item, or null when it has none, or one that this version of the app can't read. */
fun <T> CatalogueItem.edge(serializer: KSerializer<T>): T? = edgeFromJson(serializer, edge)

/** The same for an [edge] that is read without its item. */
fun <T> edgeFromJson(serializer: KSerializer<T>, edge: String?): T? = try {
    edge?.let { EdgeJson.decodeFromString(serializer, it) }
} catch (_: SerializationException) {
    null
}

private val EdgeJson = Json { ignoreUnknownKeys = true }
