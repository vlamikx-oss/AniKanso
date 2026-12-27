// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.credits.data

import com.apollographql.apollo.ApolloClient
import com.apollographql.apollo.api.Query
import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.common.Lane
import dev.vlamikx.anikanso.core.model.VoiceActorLanguage
import dev.vlamikx.anikanso.core.network.executeForData
import dev.vlamikx.anikanso.core.network.graphql.type.StaffLanguage
import dev.vlamikx.anikanso.core.network.inLane
import dev.vlamikx.anikanso.feature.credits.data.graphql.CharacterMediaQuery
import dev.vlamikx.anikanso.feature.credits.data.graphql.CharacterQuery
import dev.vlamikx.anikanso.feature.credits.data.graphql.StaffCharactersQuery
import dev.vlamikx.anikanso.feature.credits.data.graphql.StaffMediaQuery
import dev.vlamikx.anikanso.feature.credits.data.graphql.StaffQuery
import dev.vlamikx.anikanso.feature.credits.data.graphql.StudioMediaQuery
import dev.vlamikx.anikanso.feature.credits.data.graphql.StudioQuery
import dev.zacsweers.metro.Inject

/** Asks AniList, with the operations in `src/commonMain/graphql`. */
@Inject
internal class ApolloCreditsRemoteDataSource(private val client: ApolloClient) : CreditsRemoteDataSource {

    override suspend fun character(id: Int, voiceActors: VoiceActorLanguage, lane: Lane): Result<FetchedPerson> =
        find(CharacterQuery(id, voiceActors.toApi()), lane) { it.Character?.toPerson() }

    override suspend fun characterMedia(
        id: Int,
        voiceActors: VoiceActorLanguage,
        page: Int,
        lane: Lane,
    ): Result<FetchedPage<FetchedMedia>> = find(CharacterMediaQuery(id, voiceActors.toApi(), page), lane) { data ->
        data.Character?.let { it.media?.characterMediaPageFields.toPage() }
    }

    override suspend fun staff(id: Int, lane: Lane): Result<FetchedPerson> =
        find(StaffQuery(id), lane) { it.Staff?.toPerson() }

    override suspend fun staffMedia(id: Int, page: Int, lane: Lane): Result<FetchedPage<FetchedMedia>> =
        find(StaffMediaQuery(id, page), lane) { data ->
            data.Staff?.let { it.staffMedia?.staffMediaPageFields.toPage() }
        }

    override suspend fun staffCharacters(id: Int, page: Int, lane: Lane): Result<FetchedPage<FetchedCharacter>> =
        find(StaffCharactersQuery(id, page), lane) { data ->
            data.Staff?.let { it.characterMedia?.staffCharacterPageFields.toPage() }
        }

    override suspend fun studio(id: Int, lane: Lane): Result<FetchedPerson> =
        find(StudioQuery(id), lane) { it.Studio?.toPerson() }

    override suspend fun studioMedia(id: Int, page: Int, lane: Lane): Result<FetchedPage<FetchedMedia>> =
        find(StudioMediaQuery(id, page), lane) { data ->
            data.Studio?.let { it.media?.studioMediaPageFields.toPage() }
        }

    /** What [read] finds in the answer, or `AppError.NotFound` when AniList leaves it out. */
    private suspend fun <D : Query.Data, T : Any> find(query: Query<D>, lane: Lane, read: (D) -> T?): Result<T> =
        client.query(query).inLane(lane).executeForData().fold(
            onSuccess = { data -> read(data)?.let { Result.success(it) } ?: Result.failure(AppError.NotFound()) },
            onFailure = { Result.failure(it) },
        )
}

private fun VoiceActorLanguage.toApi(): StaffLanguage = StaffLanguage.valueOf(name)
