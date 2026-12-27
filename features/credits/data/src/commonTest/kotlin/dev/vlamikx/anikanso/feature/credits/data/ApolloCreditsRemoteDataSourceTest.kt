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
import dev.vlamikx.anikanso.core.model.MediaTitle
import dev.vlamikx.anikanso.core.model.PersonCard
import dev.vlamikx.anikanso.core.model.PersonKind
import dev.vlamikx.anikanso.core.model.PersonName
import dev.vlamikx.anikanso.core.model.VoiceActorLanguage
import dev.vlamikx.anikanso.core.network.graphql.fragment.CharacterCardFields
import dev.vlamikx.anikanso.core.network.graphql.fragment.MediaCardFields
import dev.vlamikx.anikanso.core.network.graphql.fragment.StaffCardFields
import dev.vlamikx.anikanso.core.network.graphql.fragment.StudioCardFields
import dev.vlamikx.anikanso.core.network.graphql.type.StaffLanguage
import dev.vlamikx.anikanso.core.network.toMediaCard
import dev.vlamikx.anikanso.feature.credits.data.graphql.CharacterMediaQuery
import dev.vlamikx.anikanso.feature.credits.data.graphql.CharacterQuery
import dev.vlamikx.anikanso.feature.credits.data.graphql.StaffCharactersQuery
import dev.vlamikx.anikanso.feature.credits.data.graphql.StaffMediaQuery
import dev.vlamikx.anikanso.feature.credits.data.graphql.StaffQuery
import dev.vlamikx.anikanso.feature.credits.data.graphql.StudioMediaQuery
import dev.vlamikx.anikanso.feature.credits.data.graphql.StudioQuery
import dev.vlamikx.anikanso.feature.credits.data.graphql.fragment.CharacterMediaPageFields
import dev.vlamikx.anikanso.feature.credits.data.graphql.fragment.StaffCharacterPageFields
import dev.vlamikx.anikanso.feature.credits.data.graphql.fragment.StaffMediaPageFields
import dev.vlamikx.anikanso.feature.credits.data.graphql.fragment.StudioMediaPageFields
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

        val expected = FetchedPerson(
            card = PersonCard(PersonKind.CHARACTER, 1, PersonName(first = "Mia")),
            info = StoredPerson(
                alternativeNames = listOf("Mi", "M"),
                spoilerNames = listOf("Moon"),
                favourites = 23,
                isFavouriteBlocked = true,
                birthday = StoredDate(month = 6, day = 26),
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

        assertEquals(StoredPerson(), character.info)
        assertEquals(FetchedPage(emptyList(), hasNextPage = false), character.media)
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

    @Test
    fun aStaffMemberComesWithEverythingAndBothLists() = runTest {
        client.enqueueTestResponse(StaffQuery(9), StaffQuery.Data(fullStaff))

        val expected = FetchedPerson(
            card = PersonCard(PersonKind.STAFF, 9, PersonName()),
            info = StoredPerson(
                alternativeNames = listOf("Yu"),
                favourites = 12,
                birthday = StoredDate(1992, 3, 27),
                age = "34",
                gender = "Female",
                bloodType = "AB",
                yearsActive = listOf(2003),
                homeTown = "Sanmu",
                occupations = listOf("Voice Actor"),
                description = "d",
            ),
            media = staffTitles,
            characters = played,
        )
        assertEquals(expected, remote.staff(9).getOrThrow())
    }

    @Test
    fun laterPagesOfAStaffMembersListsAreLikeTheFirst() = runTest {
        val media = StaffMediaQuery.StaffMedia("MediaConnection", staffMediaPage)
        client.enqueueTestResponse(StaffMediaQuery(9, 2), StaffMediaQuery.Data(StaffMediaQuery.Staff(media)))
        assertEquals(staffTitles, remote.staffMedia(9, page = 2).getOrThrow())

        val characters = StaffCharactersQuery.CharacterMedia("MediaConnection", staffCharacterPage)
        client.enqueueTestResponse(
            StaffCharactersQuery(9, 2),
            StaffCharactersQuery.Data(StaffCharactersQuery.Staff(characters)),
        )
        assertEquals(played, remote.staffCharacters(9, page = 2).getOrThrow())
    }

    @Test
    fun aStudioComesWithItsTitlesAndGoesOn() = runTest {
        val studio = StudioQuery.Studio(
            __typename = "Studio",
            favourites = 3,
            media = StudioQuery.Media("MediaConnection", studioMediaPage),
            studioCardFields = StudioCardFields(id = 7, name = "Pier"),
        )
        client.enqueueTestResponse(StudioQuery(7), StudioQuery.Data(studio))
        val expected = FetchedPerson(
            card = PersonCard(PersonKind.STUDIO, 7, PersonName(full = "Pier")),
            info = StoredPerson(favourites = 3),
            media = studioTitles,
        )
        assertEquals(expected, remote.studio(7).getOrThrow())

        val media = StudioMediaQuery.Media("MediaConnection", studioMediaPage)
        client.enqueueTestResponse(StudioMediaQuery(7, 2), StudioMediaQuery.Data(StudioMediaQuery.Studio(media)))
        assertEquals(studioTitles, remote.studioMedia(7, page = 2).getOrThrow())
    }

    @Test
    fun whoAniListLeavesOutIsNotFound() = runTest {
        client.enqueueTestResponse(StaffQuery(9), StaffQuery.Data(null))
        assertIs<AppError.NotFound>(remote.staff(9).exceptionOrNull())

        client.enqueueTestResponse(StudioQuery(7), StudioQuery.Data(null))
        assertIs<AppError.NotFound>(remote.studio(7).exceptionOrNull())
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

private val titles = FetchedPage(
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

private val unknownType = cardFields.copy(type = ApiMediaType.UNKNOWN__)

/** Two roles on one title, one without a role, one of a type that the app doesn't know, and none. */
private val staffMediaPage = StaffMediaPageFields(
    pageInfo = StaffMediaPageFields.PageInfo(hasNextPage = true),
    edges = listOf(
        StaffMediaPageFields.Edge("Director", StaffMediaPageFields.Node("Media", cardFields)),
        StaffMediaPageFields.Edge("Script ", StaffMediaPageFields.Node("Media", cardFields)),
        StaffMediaPageFields.Edge("", StaffMediaPageFields.Node("Media", cardFields)),
        StaffMediaPageFields.Edge("Music", StaffMediaPageFields.Node("Media", unknownType)),
        StaffMediaPageFields.Edge("Music", node = null),
        null,
    ),
)

private val staffTitles = FetchedPage(
    items = listOf("Director", "Script", null).map {
        FetchedMedia(checkNotNull(cardFields.toMediaCard()), staffRole = it)
    },
    hasNextPage = true,
)

/** Two characters in one title, one in a title that AniList says little of, and a title without any. */
private val staffCharacterPage = StaffCharacterPageFields(
    pageInfo = StaffCharacterPageFields.PageInfo(hasNextPage = false),
    edges = listOf(
        StaffCharacterPageFields.Edge(
            characters = listOf(playedCharacter(1), null, playedCharacter(2)),
            node = StaffCharacterPageFields.Node(false, StaffCharacterPageFields.Title("Pier", null, null)),
        ),
        StaffCharacterPageFields.Edge(listOf(playedCharacter(3)), node = null),
        StaffCharacterPageFields.Edge(characters = null, node = null),
        null,
    ),
)

private fun playedCharacter(id: Int) =
    StaffCharacterPageFields.Character("Character", CharacterCardFields(id = id, name = null, image = null))

private val played = MediaTitle("Pier", null, null).let { pier ->
    FetchedPage(
        items = listOf(Triple(1, pier, false), Triple(2, pier, false), Triple(3, null, true))
            .map { (id, title, isAdult) ->
                FetchedCharacter(PersonCard(PersonKind.CHARACTER, id, PersonName()), title, isAdult)
            },
        hasNextPage = false,
    )
}

private val studioMediaPage = StudioMediaPageFields(
    pageInfo = StudioMediaPageFields.PageInfo(hasNextPage = true),
    nodes = listOf(
        StudioMediaPageFields.Node("Media", cardFields),
        StudioMediaPageFields.Node("Media", unknownType),
        null,
    ),
)

private val studioTitles =
    FetchedPage(listOf(FetchedMedia(checkNotNull(cardFields.toMediaCard()))), hasNextPage = true)

private val fullStaff = StaffQuery.Staff(
    __typename = "Staff",
    name = StaffQuery.Name(listOf("Yu", " ")),
    favourites = 12,
    isFavouriteBlocked = false,
    gender = "Female",
    dateOfBirth = StaffQuery.DateOfBirth(1992, 3, 27),
    // AniList gives a date without any part for whoever is alive.
    dateOfDeath = StaffQuery.DateOfDeath(null, null, null),
    age = 34,
    bloodType = "AB",
    yearsActive = listOf(2003),
    homeTown = "Sanmu",
    primaryOccupations = listOf("Voice Actor", null, ""),
    description = "d",
    staffMedia = StaffQuery.StaffMedia("MediaConnection", staffMediaPage),
    characterMedia = StaffQuery.CharacterMedia("MediaConnection", staffCharacterPage),
    staffCardFields = StaffCardFields(id = 9, name = null, image = null),
)
