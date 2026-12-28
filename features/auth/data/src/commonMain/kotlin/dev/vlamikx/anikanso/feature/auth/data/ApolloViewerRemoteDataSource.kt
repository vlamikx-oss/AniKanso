// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.auth.data

import com.apollographql.apollo.ApolloCall
import com.apollographql.apollo.ApolloClient
import com.apollographql.apollo.api.Optional
import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.common.Lane
import dev.vlamikx.anikanso.core.database.ViewerEntity
import dev.vlamikx.anikanso.core.model.ViewerOptionValues
import dev.vlamikx.anikanso.core.network.asViewer
import dev.vlamikx.anikanso.core.network.executeForData
import dev.vlamikx.anikanso.core.network.graphql.type.ScoreFormat
import dev.vlamikx.anikanso.core.network.graphql.type.UserStaffNameLanguage
import dev.vlamikx.anikanso.core.network.graphql.type.UserTitleLanguage
import dev.vlamikx.anikanso.core.network.inLane
import dev.vlamikx.anikanso.core.network.withCandidateToken
import dev.vlamikx.anikanso.feature.auth.api.ViewerOption
import dev.vlamikx.anikanso.feature.auth.data.graphql.UpdateViewerOptionMutation
import dev.vlamikx.anikanso.feature.auth.data.graphql.ViewerQuery
import dev.vlamikx.anikanso.feature.auth.domain.ViewerToken
import dev.zacsweers.metro.Inject
import dev.vlamikx.anikanso.core.model.ScoreFormat as ModelScoreFormat

/** Asks AniList, with the operations in `src/commonMain/graphql`. */
@Inject
internal class ApolloViewerRemoteDataSource(private val client: ApolloClient) : ViewerRemoteDataSource {

    override suspend fun viewer(lane: Lane): Result<ViewerEntity> = client.query(ViewerQuery()).fetch(lane)

    override suspend fun viewerOf(candidate: ViewerToken, lane: Lane): Result<ViewerEntity> =
        client.query(ViewerQuery()).withCandidateToken(candidate.value).fetch(lane)

    override suspend fun update(option: ViewerOption, lane: Lane): Result<Int> =
        client.mutation(option.toMutation()).asViewer().inLane(lane).executeForData().fold(
            onSuccess = { data ->
                data.UpdateUser?.let { Result.success(it.id) } ?: Result.failure(AppError.NotFound())
            },
            onFailure = { Result.failure(it) },
        )

    private suspend fun ApolloCall<ViewerQuery.Data>.fetch(lane: Lane): Result<ViewerEntity> =
        inLane(lane).executeForData().fold(
            onSuccess = { data ->
                // AniList answers a request without a token with a 401, so this is an answer it never gives.
                data.Viewer?.let { Result.success(it.toEntity()) } ?: Result.failure(AppError.NotFound())
            },
            onFailure = { Result.failure(it) },
        )
}

/** The options that aren't given stay out of the request. */
private fun ViewerOption.toMutation(): UpdateViewerOptionMutation = when (this) {
    is ViewerOption.Titles -> UpdateViewerOptionMutation(
        titleLanguage = Optional.present(UserTitleLanguage.valueOf(language.name)),
    )

    is ViewerOption.Names -> UpdateViewerOptionMutation(
        staffNameLanguage = Optional.present(UserStaffNameLanguage.valueOf(language.name)),
    )

    is ViewerOption.Scores -> UpdateViewerOptionMutation(
        scoreFormat = Optional.present(ScoreFormat.valueOf(format.name)),
    )

    is ViewerOption.AdultContent -> UpdateViewerOptionMutation(displayAdultContent = Optional.present(shown))
}

/** An option AniList leaves out, or has a new value for, is as a Guest's, and scores are out of 10, as a new account's. */
private fun ViewerQuery.Viewer.toEntity(): ViewerEntity {
    val guest = ViewerOptionValues.Guest
    val anime = mediaListOptions?.animeList
    return ViewerEntity(
        id = id,
        name = name,
        avatarMedium = avatar?.medium,
        avatarLarge = avatar?.large,
        bannerImage = bannerImage,
        siteUrl = siteUrl,
        titleLanguage = options?.titleLanguage.toModel(guest.titleLanguage),
        staffNameLanguage = options?.staffNameLanguage.toModel(guest.staffNameLanguage),
        displayAdultContent = options?.displayAdultContent ?: guest.displayAdultContent,
        scoreFormat = mediaListOptions?.scoreFormat.toModel(ModelScoreFormat.POINT_10),
        animeCustomLists = anime?.customLists.orEmpty().filterNotNull(),
        mangaCustomLists = mediaListOptions?.mangaList?.customLists.orEmpty().filterNotNull(),
        advancedScoringEnabled = anime?.advancedScoringEnabled ?: false,
        advancedScoringSections = anime?.advancedScoring.orEmpty().filterNotNull(),
    )
}

/** The value of [E] with the same name as Apollo's enum value, or [default] when [E] has none. */
private inline fun <reified E : Enum<E>> Enum<*>?.toModel(default: E): E =
    enumValues<E>().find { it.name == this?.name } ?: default
