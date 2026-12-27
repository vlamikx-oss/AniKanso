// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.credits.data

import com.apollographql.apollo.ApolloClient
import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.common.Lane
import dev.vlamikx.anikanso.core.model.VoiceActorLanguage
import dev.vlamikx.anikanso.core.network.executeForData
import dev.vlamikx.anikanso.core.network.graphql.type.StaffLanguage
import dev.vlamikx.anikanso.core.network.inLane
import dev.vlamikx.anikanso.core.network.toMediaCard
import dev.vlamikx.anikanso.core.network.toModel
import dev.vlamikx.anikanso.core.network.toPersonCard
import dev.vlamikx.anikanso.feature.credits.data.graphql.CharacterMediaQuery
import dev.vlamikx.anikanso.feature.credits.data.graphql.CharacterQuery
import dev.vlamikx.anikanso.feature.credits.data.graphql.fragment.CharacterMediaPageFields
import dev.zacsweers.metro.Inject

/** Asks AniList, with the operations in `src/commonMain/graphql`. */
@Inject
internal class ApolloCreditsRemoteDataSource(private val client: ApolloClient) : CreditsRemoteDataSource {

    override suspend fun character(
        characterId: Int,
        voiceActors: VoiceActorLanguage,
        lane: Lane,
    ): Result<FetchedCharacter> =
        client.query(CharacterQuery(characterId, voiceActors.toApi())).inLane(lane).executeForData()
            .orNotFound { it.Character?.toCharacter() }

    override suspend fun characterMedia(
        characterId: Int,
        voiceActors: VoiceActorLanguage,
        page: Int,
        lane: Lane,
    ): Result<FetchedMediaPage> =
        client.query(CharacterMediaQuery(characterId, voiceActors.toApi(), page)).inLane(lane).executeForData()
            .orNotFound { data -> data.Character?.let { it.media?.characterMediaPageFields.toPage() } }
}

/** What [read] finds in the answer, or `AppError.NotFound` when AniList leaves it out. */
private fun <D, T : Any> Result<D>.orNotFound(read: (D) -> T?): Result<T> = fold(
    onSuccess = { data -> read(data)?.let { Result.success(it) } ?: Result.failure(AppError.NotFound()) },
    onFailure = { Result.failure(it) },
)

private fun VoiceActorLanguage.toApi(): StaffLanguage = StaffLanguage.valueOf(name)

private fun CharacterQuery.Character.toCharacter() = FetchedCharacter(
    card = characterCardFields.toPersonCard(),
    info = StoredCharacter(
        alternativeNames = name?.alternative.toNames(),
        spoilerNames = name?.alternativeSpoiler.toNames(),
        favourites = favourites,
        isFavouriteBlocked = isFavouriteBlocked,
        birthYear = dateOfBirth?.year,
        birthMonth = dateOfBirth?.month,
        birthDay = dateOfBirth?.day,
        age = age.orNullIfBlank(),
        gender = gender.orNullIfBlank(),
        bloodType = bloodType.orNullIfBlank(),
        description = description.orNullIfBlank(),
    ),
    media = media?.characterMediaPageFields.toPage(),
)

private fun List<String?>?.toNames(): List<String> = orEmpty().mapNotNull { it.orNullIfBlank() }.distinct()

private fun String?.orNullIfBlank(): String? = this?.trim()?.ifEmpty { null }

/** Without the media of a type that the app doesn't know. */
private fun CharacterMediaPageFields?.toPage() = FetchedMediaPage(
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
