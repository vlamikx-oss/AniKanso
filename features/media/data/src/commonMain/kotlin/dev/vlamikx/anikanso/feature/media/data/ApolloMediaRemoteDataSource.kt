// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.media.data

import com.apollographql.apollo.ApolloClient
import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.common.Lane
import dev.vlamikx.anikanso.core.database.StoredLink
import dev.vlamikx.anikanso.core.database.StoredStudio
import dev.vlamikx.anikanso.core.database.StoredTag
import dev.vlamikx.anikanso.core.model.MediaRelation
import dev.vlamikx.anikanso.core.model.VoiceActorLanguage
import dev.vlamikx.anikanso.core.network.executeForData
import dev.vlamikx.anikanso.core.network.graphql.type.ExternalLinkType
import dev.vlamikx.anikanso.core.network.graphql.type.StaffLanguage
import dev.vlamikx.anikanso.core.network.inLane
import dev.vlamikx.anikanso.core.network.toMediaCard
import dev.vlamikx.anikanso.core.network.toModel
import dev.vlamikx.anikanso.core.network.toPersonCard
import dev.vlamikx.anikanso.feature.media.data.graphql.MediaSectionsQuery
import dev.vlamikx.anikanso.feature.media.data.graphql.MediaTopQuery
import dev.zacsweers.metro.Inject

/** Asks AniList, with the operations in `src/commonMain/graphql`. */
@Inject
internal class ApolloMediaRemoteDataSource(private val client: ApolloClient) : MediaRemoteDataSource {

    override suspend fun top(mediaId: Int, lane: Lane): Result<FetchedTop> =
        client.query(MediaTopQuery(mediaId)).inLane(lane).executeForData().fold(
            // A media of a type the app doesn't know has no page here, as one that AniList leaves out.
            onSuccess = { data ->
                data.Media?.toTop()?.let { Result.success(it) } ?: Result.failure(AppError.NotFound())
            },
            onFailure = { Result.failure(it) },
        )

    override suspend fun sections(mediaId: Int, voiceActors: VoiceActorLanguage, lane: Lane): Result<FetchedSections> =
        client.query(MediaSectionsQuery(mediaId, StaffLanguage.valueOf(voiceActors.name))).inLane(lane)
            .executeForData().fold(
                onSuccess = { data ->
                    data.Media?.let { Result.success(it.toSections()) } ?: Result.failure(AppError.NotFound())
                },
                onFailure = { Result.failure(it) },
            )
}

private fun MediaTopQuery.Media.toTop(): FetchedTop? {
    val card = mediaCardFields.toMediaCard() ?: return null
    return FetchedTop(
        card = card,
        synonyms = synonyms.orEmpty().filterNotNull(),
        bannerImage = bannerImage,
        description = description,
        startDate = FetchedDate(startDate?.year, startDate?.month, startDate?.day),
        endDate = FetchedDate(endDate?.year, endDate?.month, endDate?.day),
        season = season.toModel(),
        seasonYear = seasonYear,
        duration = duration,
        source = source.toModel(),
        meanScore = meanScore,
        popularity = popularity,
        favourites = favourites,
        isFavouriteBlocked = isFavouriteBlocked,
        trailer = trailer?.toTrailer(),
        tags = tags.orEmpty().mapNotNull { it?.toTag() },
        studios = studios?.edges.orEmpty().mapNotNull { it?.toStudio() },
        externalLinks = externalLinks.orEmpty().mapNotNull { it?.toLink() },
    )
}

/** Null without what a link to it needs. AniList has some ids with a tab at the end, in the still's address too. */
private fun MediaTopQuery.Trailer.toTrailer(): FetchedTrailer? {
    return FetchedTrailer(id?.trim() ?: return null, site ?: return null, thumbnail?.filterNot { it.isWhitespace() })
}

/** What AniList doesn't say about a tag counts as the worse case, as in a card: a spoiler, and adult. */
private fun MediaTopQuery.Tag.toTag() = StoredTag(
    id = id,
    name = name,
    rank = rank,
    description = description,
    isMediaSpoiler = isMediaSpoiler ?: true,
    isGeneralSpoiler = isGeneralSpoiler ?: true,
    isAdult = isAdult ?: true,
)

private fun MediaTopQuery.Edge.toStudio(): StoredStudio? =
    node?.let { StoredStudio(it.id, it.name, isMain = isMain, isAnimationStudio = it.isAnimationStudio) }

private fun MediaTopQuery.ExternalLink.toLink(): StoredLink? = url?.let {
    StoredLink(
        url = it,
        site = site,
        isStreaming = type == ExternalLinkType.STREAMING,
        language = language,
        isDisabled = isDisabled ?: false,
    )
}

private fun MediaSectionsQuery.Media.toSections() = FetchedSections(
    characters = FetchedPage(
        items = characters?.edges.orEmpty().mapNotNull { it?.toCharacter() },
        hasNextPage = characters?.pageInfo?.hasNextPage ?: false,
    ),
    staff = FetchedPage(
        items = staff?.edges.orEmpty().mapNotNull { it?.toStaff() },
        hasNextPage = staff?.pageInfo?.hasNextPage ?: false,
    ),
    relations = relations?.edges.orEmpty().mapNotNull { it?.toRelation() },
)

private fun MediaSectionsQuery.Edge.toCharacter(): FetchedCharacter? = node?.let { character ->
    FetchedCharacter(
        card = character.characterCardFields.toPersonCard(),
        role = role.toModel(),
        voiceActor = voiceActors.orEmpty().firstNotNullOfOrNull { it?.staffCardFields?.toPersonCard() },
    )
}

private fun MediaSectionsQuery.Edge1.toStaff(): FetchedStaff? =
    node?.let { FetchedStaff(it.staffCardFields.toPersonCard(), role?.takeUnless(String::isBlank)) }

/** Null for a media of a type the app doesn't know. A relation it doesn't know is one of the others. */
private fun MediaSectionsQuery.Edge2.toRelation(): FetchedRelation? = node?.let { media ->
    FetchedRelation(
        card = media.mediaCardFields.toMediaCard() ?: return null,
        relation = relationType.toModel<MediaRelation>() ?: MediaRelation.OTHER,
        startDate = FetchedDate(media.startDate?.year, media.startDate?.month, media.startDate?.day),
    )
}
