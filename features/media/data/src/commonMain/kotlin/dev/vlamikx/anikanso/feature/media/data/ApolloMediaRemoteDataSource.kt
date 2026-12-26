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
import dev.vlamikx.anikanso.feature.media.data.graphql.MediaCharactersQuery
import dev.vlamikx.anikanso.feature.media.data.graphql.MediaRecommendationsQuery
import dev.vlamikx.anikanso.feature.media.data.graphql.MediaRelationsQuery
import dev.vlamikx.anikanso.feature.media.data.graphql.MediaSectionsQuery
import dev.vlamikx.anikanso.feature.media.data.graphql.MediaStaffQuery
import dev.vlamikx.anikanso.feature.media.data.graphql.MediaTopQuery
import dev.vlamikx.anikanso.feature.media.data.graphql.fragment.CharacterPageFields
import dev.vlamikx.anikanso.feature.media.data.graphql.fragment.RecommendationPageFields
import dev.vlamikx.anikanso.feature.media.data.graphql.fragment.RelationFields
import dev.vlamikx.anikanso.feature.media.data.graphql.fragment.StaffPageFields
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
        client.query(MediaSectionsQuery(mediaId, voiceActors.toApi())).inLane(lane).executeForData()
            .ofMedia({ it.Media }) { it.toSections() }

    override suspend fun characters(
        mediaId: Int,
        voiceActors: VoiceActorLanguage,
        page: Int,
        lane: Lane,
    ): Result<FetchedPage<FetchedCharacter>> =
        client.query(MediaCharactersQuery(mediaId, voiceActors.toApi(), page)).inLane(lane).executeForData()
            .ofMedia({ it.Media }) { it.characters?.characterPageFields.toPage() }

    override suspend fun staff(mediaId: Int, page: Int, lane: Lane): Result<FetchedPage<FetchedStaff>> =
        client.query(MediaStaffQuery(mediaId, page)).inLane(lane).executeForData()
            .ofMedia({ it.Media }) { it.staff?.staffPageFields.toPage() }

    override suspend fun relations(mediaId: Int, lane: Lane): Result<List<FetchedRelation>> =
        client.query(MediaRelationsQuery(mediaId)).inLane(lane).executeForData()
            .ofMedia({ it.Media }) { it.relations?.relationFields.toRelations() }

    override suspend fun recommendations(
        mediaId: Int,
        page: Int,
        lane: Lane,
    ): Result<FetchedPage<FetchedRecommendation>> =
        client.query(MediaRecommendationsQuery(mediaId, page)).inLane(lane).executeForData()
            .ofMedia({ it.Media }) { it.recommendations?.recommendationPageFields.toPage() }
}

/** What [read] makes of the media, or `AppError.NotFound` when AniList leaves it out. */
private fun <D, M : Any, T> Result<D>.ofMedia(media: (D) -> M?, read: (M) -> T): Result<T> = fold(
    onSuccess = { data -> media(data)?.let { Result.success(read(it)) } ?: Result.failure(AppError.NotFound()) },
    onFailure = { Result.failure(it) },
)

private fun VoiceActorLanguage.toApi(): StaffLanguage = StaffLanguage.valueOf(name)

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
    characters = characters?.characterPageFields.toPage(),
    staff = staff?.staffPageFields.toPage(),
    relations = relations?.relationFields.toRelations(),
    recommendations = recommendations?.recommendationPageFields.toPage(),
)

private fun CharacterPageFields?.toPage() = FetchedPage(
    items = this?.edges.orEmpty().mapNotNull { it?.toCharacter() },
    hasNextPage = this?.pageInfo?.hasNextPage ?: false,
)

private fun CharacterPageFields.Edge.toCharacter(): FetchedCharacter? = node?.let { character ->
    FetchedCharacter(
        card = character.characterCardFields.toPersonCard(),
        role = role.toModel(),
        voiceActor = voiceActors.orEmpty().firstNotNullOfOrNull { it?.staffCardFields?.toPersonCard() },
    )
}

private fun StaffPageFields?.toPage() = FetchedPage(
    items = this?.edges.orEmpty().mapNotNull { it?.toStaff() },
    hasNextPage = this?.pageInfo?.hasNextPage ?: false,
)

private fun StaffPageFields.Edge.toStaff(): FetchedStaff? =
    node?.let { FetchedStaff(it.staffCardFields.toPersonCard(), role?.takeUnless(String::isBlank)) }

private fun RelationFields?.toRelations(): List<FetchedRelation> =
    this?.edges.orEmpty().mapNotNull { it?.toRelation() }

/** Null for a media of a type the app doesn't know. A relation it doesn't know is one of the others. */
private fun RelationFields.Edge.toRelation(): FetchedRelation? = node?.let { media ->
    FetchedRelation(
        card = media.mediaCardFields.toMediaCard() ?: return null,
        relation = relationType.toModel<MediaRelation>() ?: MediaRelation.OTHER,
        startDate = FetchedDate(media.startDate?.year, media.startDate?.month, media.startDate?.day),
    )
}

/** AniList leaves out the media of some, which was deleted. */
private fun RecommendationPageFields?.toPage() = FetchedPage(
    items = this?.nodes.orEmpty().mapNotNull { node ->
        node?.mediaRecommendation?.mediaCardFields?.toMediaCard()?.let { FetchedRecommendation(it, node.rating ?: 0) }
    },
    hasNextPage = this?.pageInfo?.hasNextPage ?: false,
)
