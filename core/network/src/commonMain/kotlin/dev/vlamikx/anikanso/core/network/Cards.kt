// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.network

import dev.vlamikx.anikanso.core.model.AiringEpisode
import dev.vlamikx.anikanso.core.model.MediaCard
import dev.vlamikx.anikanso.core.model.MediaCover
import dev.vlamikx.anikanso.core.model.MediaFormat
import dev.vlamikx.anikanso.core.model.MediaStatus
import dev.vlamikx.anikanso.core.model.MediaTitle
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.PersonCard
import dev.vlamikx.anikanso.core.model.PersonImage
import dev.vlamikx.anikanso.core.model.PersonKind
import dev.vlamikx.anikanso.core.model.PersonName
import dev.vlamikx.anikanso.core.network.graphql.fragment.CharacterCardFields
import dev.vlamikx.anikanso.core.network.graphql.fragment.MediaCardFields
import dev.vlamikx.anikanso.core.network.graphql.fragment.StaffCardFields
import dev.vlamikx.anikanso.core.network.graphql.fragment.StudioCardFields
import kotlin.time.Instant

/**
 * The card this media is shown as, or null when its type is neither anime nor manga: AniList may add one, and the app
 * has no screen for it. A format or status the app doesn't know is unknown, as one AniList leaves out is.
 */
fun MediaCardFields.toMediaCard(): MediaCard? {
    val type = type.toModel<MediaType>() ?: return null
    return MediaCard(
        id = id,
        type = type,
        format = format.toModel<MediaFormat>(),
        status = status.toModel<MediaStatus>(),
        // Adult media stay hidden until the Viewer asks for them, so when AniList doesn't say, this counts as one.
        isAdult = isAdult ?: true,
        title = MediaTitle(romaji = title?.romaji, english = title?.english, native = title?.native),
        cover = MediaCover(
            medium = coverImage?.medium,
            large = coverImage?.large,
            extraLarge = coverImage?.extraLarge,
            color = coverImage?.color,
        ),
        episodes = episodes,
        chapters = chapters,
        volumes = volumes,
        startYear = startDate?.year,
        weightedScore = weightedScore,
        genres = genres.orEmpty().filterNotNull(),
        nextAiringEpisode = nextAiringEpisode?.let {
            AiringEpisode(it.episode, Instant.fromEpochSeconds(it.airingAt.toLong()))
        },
    )
}

fun CharacterCardFields.toPersonCard(): PersonCard = PersonCard(
    kind = PersonKind.CHARACTER,
    id = id,
    name = PersonName(name?.first, name?.middle, name?.last, name?.full, name?.native),
    image = image?.let { PersonImage(medium = it.medium, large = it.large) },
)

fun StaffCardFields.toPersonCard(): PersonCard = PersonCard(
    kind = PersonKind.STAFF,
    id = id,
    name = PersonName(name?.first, name?.middle, name?.last, name?.full, name?.native),
    image = image?.let { PersonImage(medium = it.medium, large = it.large) },
)

fun StudioCardFields.toPersonCard(): PersonCard =
    PersonCard(kind = PersonKind.STUDIO, id = id, name = PersonName(full = name))

/** The value of [E] with the same name as Apollo's enum value, or null when [E] has none. */
private inline fun <reified E : Enum<E>> Enum<*>?.toModel(): E? = enumValues<E>().find { it.name == this?.name }
