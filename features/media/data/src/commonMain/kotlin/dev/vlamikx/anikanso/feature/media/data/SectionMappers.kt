// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.media.data

import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.MediaRelation
import dev.vlamikx.anikanso.core.network.toMediaCard
import dev.vlamikx.anikanso.core.network.toModel
import dev.vlamikx.anikanso.core.network.toPersonCard
import dev.vlamikx.anikanso.feature.media.data.graphql.MediaSectionsQuery
import dev.vlamikx.anikanso.feature.media.data.graphql.fragment.CharacterPageFields
import dev.vlamikx.anikanso.feature.media.data.graphql.fragment.RecommendationPageFields
import dev.vlamikx.anikanso.feature.media.data.graphql.fragment.RelationFields
import dev.vlamikx.anikanso.feature.media.data.graphql.fragment.StaffPageFields
import dev.vlamikx.anikanso.feature.media.domain.RankingKind

// What AniList answers about a title's people, the titles around it and its stats, as the app stores it.

internal fun MediaSectionsQuery.Media.toSections() = FetchedSections(
    characters = characters?.characterPageFields.toPage(),
    staff = staff?.staffPageFields.toPage(),
    relations = relations?.relationFields.toRelations(),
    recommendations = recommendations?.recommendationPageFields.toPage(),
    stats = StoredStats(
        statuses = stats?.statusDistribution.orEmpty()
            .mapNotNull { spread ->
                spread?.status.toModel<MediaListStatus>()?.let { it to (spread?.amount ?: 0) }
            }.toMap(),
        scores = stats?.scoreDistribution.orEmpty()
            .mapNotNull { spread -> spread?.score?.let { it to (spread.amount ?: 0) } }.toMap(),
        rankings = rankings.orEmpty().mapNotNull { it?.toRanking() },
    ),
)

/** Null for a ranking by something that the app doesn't know. */
private fun MediaSectionsQuery.Ranking.toRanking(): StoredRanking? = type.toModel<RankingKind>()?.let {
    StoredRanking(rank, it, isAllTime = allTime ?: false, season.toModel(), year)
}

internal fun CharacterPageFields?.toPage() = FetchedPage(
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

internal fun StaffPageFields?.toPage() = FetchedPage(
    items = this?.edges.orEmpty().mapNotNull { it?.toStaff() },
    hasNextPage = this?.pageInfo?.hasNextPage ?: false,
)

private fun StaffPageFields.Edge.toStaff(): FetchedStaff? =
    node?.let { FetchedStaff(it.staffCardFields.toPersonCard(), role?.takeUnless(String::isBlank)) }

internal fun RelationFields?.toRelations(): List<FetchedRelation> = this?.edges.orEmpty().mapNotNull {
    it?.toRelation()
}

/** Null for a media of a type the app doesn't know. A relation it doesn't know is one of the others. */
private fun RelationFields.Edge.toRelation(): FetchedRelation? = node?.let { media ->
    FetchedRelation(
        card = media.mediaCardFields.toMediaCard() ?: return null,
        relation = relationType.toModel<MediaRelation>() ?: MediaRelation.OTHER,
        startDate = FetchedDate(media.startDate?.year, media.startDate?.month, media.startDate?.day),
    )
}

/** AniList leaves out the media of some, which was deleted. */
internal fun RecommendationPageFields?.toPage() = FetchedPage(
    items = this?.nodes.orEmpty().mapNotNull { node ->
        node?.mediaRecommendation?.mediaCardFields?.toMediaCard()?.let { FetchedRecommendation(it, node.rating ?: 0) }
    },
    hasNextPage = this?.pageInfo?.hasNextPage ?: false,
)
