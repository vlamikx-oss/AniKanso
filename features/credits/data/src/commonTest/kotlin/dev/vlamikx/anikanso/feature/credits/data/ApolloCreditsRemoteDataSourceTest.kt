// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.credits.data

import com.apollographql.apollo.ApolloClient
import com.apollographql.apollo.annotations.ApolloExperimental
import com.apollographql.apollo.testing.QueueTestNetworkTransport
import com.apollographql.apollo.testing.enqueueTestNetworkError
import com.apollographql.apollo.testing.enqueueTestResponse
import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.model.CharacterRole
import dev.vlamikx.anikanso.core.model.PersonCard
import dev.vlamikx.anikanso.core.model.PersonKind
import dev.vlamikx.anikanso.core.model.PersonName
import dev.vlamikx.anikanso.core.model.VoiceActorLanguage
import dev.vlamikx.anikanso.core.network.graphql.fragment.CharacterCardFields
import dev.vlamikx.anikanso.core.network.graphql.fragment.MediaCardFields
import dev.vlamikx.anikanso.core.network.graphql.fragment.StaffCardFields
import dev.vlamikx.anikanso.core.network.graphql.type.StaffLanguage
import dev.vlamikx.anikanso.core.network.toMediaCard
import dev.vlamikx.anikanso.feature.credits.data.graphql.CharacterMediaQuery
import dev.vlamikx.anikanso.feature.credits.data.graphql.CharacterQuery
import dev.vlamikx.anikanso.feature.credits.data.graphql.fragment.CharacterMediaPageFields
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import dev.vlamikx.anikanso.core.network.graphql.type.CharacterRole as ApiCharacterRole
import dev.vlamikx.anikanso.core.network.graphql.type.MediaType as ApiMediaType

/** What the Feature makes of AniList's answers, which Apollo's test transport gives (ADR-0078). */
// Apollo's test transport is experimental. Every opt-in is allowed where an API needs it (ADR-0014).
@OptIn(ApolloExperimental::class)
class ApolloCreditsRemoteDataSourceTest {

    private val client = ApolloClient.Builder().networkTransport(QueueTestNetworkTransport()).build()
    private val remote = ApolloCreditsRemoteDataSource(client)

    @Test
    fun givesEverythingThePageHas() = runTest {
        answer(full)

        val expected = FetchedCharacter(
            card = PersonCard(PersonKind.CHARACTER, 1, PersonName(first = "Mia")),
            info = StoredCharacter(
                alternativeNames = listOf("Mi", "M"),
                spoilerNames = listOf("Moon"),
                favourites = 23,
                isFavouriteBlocked = true,
                birthMonth = 6,
                birthDay = 26,
                age = "17-19",
                gender = "Female",
                bloodType = "A",
                description = "<p>d</p>",
            ),
            media = titles,
        )
        assertEquals(expected, character().getOrThrow())
    }

    @Test
    fun leavesOutWhatIsMissingOrBlank() = runTest {
        answer(
            full.copy(
                name = CharacterQuery.Name(listOf(null, "", " "), alternativeSpoiler = null),
                favourites = null,
                isFavouriteBlocked = false,
                gender = "",
                dateOfBirth = null,
                age = " ",
                bloodType = null,
                description = "",
                media = null,
            ),
        )

        val character = character().getOrThrow()

        assertEquals(StoredCharacter(), character.info)
        assertEquals(FetchedMediaPage(emptyList(), hasNextPage = false), character.media)
    }

    @Test
    fun aLaterPageOfTheTitlesIsLikeTheFirst() = runTest {
        val media = CharacterMediaQuery.Media("MediaConnection", mediaPage)
        client.enqueueTestResponse(
            CharacterMediaQuery(1, StaffLanguage.JAPANESE, 2),
            CharacterMediaQuery.Data(CharacterMediaQuery.Character(media)),
        )

        assertEquals(titles, remote.characterMedia(1, VoiceActorLanguage.JAPANESE, page = 2).getOrThrow())
    }

    @Test
    fun aCharacterThatAniListLeavesOutIsNotFound() = runTest {
        answer(null)

        assertIs<AppError.NotFound>(character().exceptionOrNull())
    }

    @Test
    fun failsWithAnAppError() = runTest {
        client.enqueueTestNetworkError()

        assertIs<AppError.Network>(character().exceptionOrNull())
    }

    private suspend fun character() = remote.character(1, VoiceActorLanguage.JAPANESE)

    private fun answer(character: CharacterQuery.Character?) =
        client.enqueueTestResponse(CharacterQuery(1, StaffLanguage.JAPANESE), CharacterQuery.Data(character))
}

private val cardFields = MediaCardFields(
    id = 1,
    type = ApiMediaType.ANIME,
    format = null,
    status = null,
    isAdult = false,
    title = MediaCardFields.Title(romaji = "Title", english = null, native = null),
    coverImage = null,
    episodes = null,
    chapters = null,
    volumes = null,
    startDate = null,
    weightedScore = null,
    genres = null,
    nextAiringEpisode = null,
)

/** One title with everything, one of a type that the app doesn't know, one that nobody speaks in, and none. */
private val mediaPage = CharacterMediaPageFields(
    pageInfo = CharacterMediaPageFields.PageInfo(hasNextPage = true),
    edges = listOf(
        CharacterMediaPageFields.Edge(
            characterRole = ApiCharacterRole.MAIN,
            voiceActors = listOf(
                null,
                voiceActor(id = 7),
                voiceActor(id = 8),
            ),
            node = CharacterMediaPageFields.Node("Media", cardFields),
        ),
        CharacterMediaPageFields.Edge(
            characterRole = ApiCharacterRole.MAIN,
            voiceActors = null,
            node = CharacterMediaPageFields.Node("Media", cardFields.copy(type = ApiMediaType.UNKNOWN__)),
        ),
        CharacterMediaPageFields.Edge(null, null, CharacterMediaPageFields.Node("Media", cardFields.copy(id = 2))),
        CharacterMediaPageFields.Edge(null, null, node = null),
        null,
    ),
)

private fun voiceActor(id: Int) =
    CharacterMediaPageFields.VoiceActor("Staff", StaffCardFields(id = id, name = null, image = null))

private val titles = FetchedMediaPage(
    items = listOf(
        FetchedMedia(
            card = checkNotNull(cardFields.toMediaCard()),
            role = CharacterRole.MAIN,
            voiceActor = PersonCard(PersonKind.STAFF, 7, PersonName()),
        ),
        FetchedMedia(checkNotNull(cardFields.copy(id = 2).toMediaCard()), role = null, voiceActor = null),
    ),
    hasNextPage = true,
)

private val full = CharacterQuery.Character(
    __typename = "Character",
    name = CharacterQuery.Name(listOf("Mi", null, " M ", "Mi"), listOf("Moon")),
    favourites = 23,
    isFavouriteBlocked = true,
    gender = "Female",
    dateOfBirth = CharacterQuery.DateOfBirth(year = null, month = 6, day = 26),
    age = "17-19",
    bloodType = "A",
    description = "<p>d</p>\n",
    media = CharacterQuery.Media("MediaConnection", mediaPage),
    characterCardFields = CharacterCardFields(
        id = 1,
        name = CharacterCardFields.Name(first = "Mia", middle = null, last = null, full = null, native = null),
        image = null,
    ),
)
