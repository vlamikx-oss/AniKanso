// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.media.data

import com.apollographql.apollo.ApolloClient
import com.apollographql.apollo.annotations.ApolloExperimental
import com.apollographql.apollo.testing.QueueTestNetworkTransport
import com.apollographql.apollo.testing.enqueueTestNetworkError
import com.apollographql.apollo.testing.enqueueTestResponse
import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.database.StoredLink
import dev.vlamikx.anikanso.core.database.StoredStudio
import dev.vlamikx.anikanso.core.database.StoredTag
import dev.vlamikx.anikanso.core.model.CharacterRole
import dev.vlamikx.anikanso.core.model.MediaCard
import dev.vlamikx.anikanso.core.model.MediaCover
import dev.vlamikx.anikanso.core.model.MediaRelation
import dev.vlamikx.anikanso.core.model.MediaSeason
import dev.vlamikx.anikanso.core.model.MediaSource
import dev.vlamikx.anikanso.core.model.MediaTitle
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.PersonCard
import dev.vlamikx.anikanso.core.model.PersonKind
import dev.vlamikx.anikanso.core.model.PersonName
import dev.vlamikx.anikanso.core.model.VoiceActorLanguage
import dev.vlamikx.anikanso.core.network.graphql.fragment.CharacterCardFields
import dev.vlamikx.anikanso.core.network.graphql.fragment.MediaCardFields
import dev.vlamikx.anikanso.core.network.graphql.fragment.StaffCardFields
import dev.vlamikx.anikanso.core.network.graphql.type.ExternalLinkType
import dev.vlamikx.anikanso.core.network.graphql.type.StaffLanguage
import dev.vlamikx.anikanso.feature.media.data.graphql.MediaSectionsQuery
import dev.vlamikx.anikanso.feature.media.data.graphql.MediaTopQuery
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import dev.vlamikx.anikanso.core.network.graphql.type.CharacterRole as ApiCharacterRole
import dev.vlamikx.anikanso.core.network.graphql.type.MediaRelation as ApiMediaRelation
import dev.vlamikx.anikanso.core.network.graphql.type.MediaSeason as ApiMediaSeason
import dev.vlamikx.anikanso.core.network.graphql.type.MediaSource as ApiMediaSource
import dev.vlamikx.anikanso.core.network.graphql.type.MediaType as ApiMediaType

/** What the Feature makes of AniList's answers, which Apollo's test transport gives (ADR-0078). */
// Apollo's test transport is experimental. Every opt-in is allowed where an API needs it (ADR-0014).
@OptIn(ApolloExperimental::class)
class ApolloMediaRemoteDataSourceTest {

    private val client = ApolloClient.Builder().networkTransport(QueueTestNetworkTransport()).build()
    private val remote = ApolloMediaRemoteDataSource(client)

    @Test
    fun givesEverythingTheTopHas() = runTest {
        answer(full)

        val expected = FetchedTop(
            card = card,
            synonyms = listOf("Other"),
            bannerImage = "b",
            description = "<i>d</i>",
            startDate = FetchedDate(2026, 4, 1),
            endDate = FetchedDate(2026),
            season = MediaSeason.SPRING,
            seasonYear = 2026,
            duration = 24,
            source = MediaSource.LIGHT_NOVEL,
            meanScore = 84,
            popularity = 125_312,
            favourites = 3_649,
            isFavouriteBlocked = true,
            trailer = FetchedTrailer("t", "youtube", "th"),
            tags = listOf(StoredTag(1, "Food", 90, "About food", false, isGeneralSpoiler = false, isAdult = false)),
            studios = listOf(StoredStudio(2, "Studio", isMain = true, isAnimationStudio = true)),
            externalLinks = listOf(StoredLink("https://example.com", "Site", true, "Japanese", isDisabled = true)),
        )
        assertEquals(expected, remote.top(1).getOrThrow())
    }

    @Test
    fun leavesOutWhatIsMissing() = runTest {
        answer(empty)

        assertEquals(FetchedTop(card), remote.top(1).getOrThrow())
    }

    @Test
    fun takesTheWorseCaseForWhatAniListDoesNotSayOfATag() = runTest {
        answer(empty.copy(tags = listOf(null, MediaTopQuery.Tag(1, "Tag", null, null, null, null, null))))

        assertEquals(
            listOf(StoredTag(1, "Tag", null, null, true, isGeneralSpoiler = true, isAdult = true)),
            remote.top(1).getOrThrow().tags,
        )
    }

    @Test
    fun skipsATrailerAndLinksThatLeadNowhere() = runTest {
        answer(
            empty.copy(
                trailer = MediaTopQuery.Trailer(id = null, site = "youtube", thumbnail = "th"),
                externalLinks = listOf(MediaTopQuery.ExternalLink(null, "Site", null, null, null)),
                studios = MediaTopQuery.Studios(listOf(null, MediaTopQuery.Edge(isMain = true, node = null))),
            ),
        )

        assertEquals(FetchedTop(card), remote.top(1).getOrThrow())
    }

    @Test
    fun trimsTheTabAtTheEndOfSomeTrailers() = runTest {
        answer(
            empty.copy(trailer = MediaTopQuery.Trailer("t\t", "youtube", "https://i.ytimg.com/vi/t\t/hqdefault.jpg")),
        )

        assertEquals(
            FetchedTrailer("t", "youtube", "https://i.ytimg.com/vi/t/hqdefault.jpg"),
            remote.top(1).getOrThrow().trailer,
        )
    }

    @Test
    fun aMediaThatAniListLeavesOutIsNotFound() = runTest {
        val unknownType = empty.copy(mediaCardFields = cardFields.copy(type = ApiMediaType.UNKNOWN__))
        for (media in listOf(null, unknownType)) {
            answer(media)
            assertIs<AppError.NotFound>(remote.top(1).exceptionOrNull())
        }
    }

    @Test
    fun failsWithAnAppError() = runTest {
        client.enqueueTestNetworkError()

        assertIs<AppError.Network>(remote.top(1).exceptionOrNull())
    }

    @Test
    fun givesTheFirstPagesAndTheRelations() = runTest {
        answerSections(
            MediaSectionsQuery.Media(
                characters = MediaSectionsQuery.Characters(
                    pageInfo = MediaSectionsQuery.PageInfo(hasNextPage = true),
                    edges = listOf(
                        null,
                        MediaSectionsQuery.Edge(
                            ApiCharacterRole.MAIN,
                            listOf(null) + listOf(5, 6).map { MediaSectionsQuery.VoiceActor("Staff", staff(it)) },
                            MediaSectionsQuery.Node("Character", CharacterCardFields(1, name = null, image = null)),
                        ),
                        MediaSectionsQuery.Edge(
                            ApiCharacterRole.UNKNOWN__,
                            voiceActors = null,
                            MediaSectionsQuery.Node("Character", CharacterCardFields(2, name = null, image = null)),
                        ),
                        MediaSectionsQuery.Edge(ApiCharacterRole.MAIN, voiceActors = null, node = null),
                    ),
                ),
                staff = MediaSectionsQuery.Staff(
                    pageInfo = null,
                    edges = listOf("Director", " ")
                        .map { MediaSectionsQuery.Edge1(it, MediaSectionsQuery.Node1("Staff", staff(5))) },
                ),
                relations = MediaSectionsQuery.Relations(
                    listOf(
                        related(ApiMediaRelation.PREQUEL),
                        related(ApiMediaRelation.UNKNOWN__),
                        related(ApiMediaRelation.PREQUEL, ApiMediaType.UNKNOWN__),
                    ),
                ),
            ),
        )

        val expected = FetchedSections(
            characters = FetchedPage(
                listOf(
                    FetchedCharacter(person(PersonKind.CHARACTER, 1), CharacterRole.MAIN, person(PersonKind.STAFF, 5)),
                    FetchedCharacter(person(PersonKind.CHARACTER, 2), role = null, voiceActor = null),
                ),
                hasNextPage = true,
            ),
            staff = FetchedPage(
                listOf("Director", null).map { FetchedStaff(person(PersonKind.STAFF, 5), it) },
                hasNextPage = false,
            ),
            relations = listOf(MediaRelation.PREQUEL, MediaRelation.OTHER)
                .map { FetchedRelation(card, it, FetchedDate(2026, 4, 1)) },
        )
        assertEquals(expected, remote.sections(1, VoiceActorLanguage.GERMAN).getOrThrow())
    }

    @Test
    fun sectionsThatAreMissingAreEmptyAndAMissingMediaIsNotFound() = runTest {
        answerSections(MediaSectionsQuery.Media(characters = null, staff = null, relations = null))
        val none = FetchedSections(FetchedPage(emptyList(), false), FetchedPage(emptyList(), false), emptyList())
        assertEquals(none, remote.sections(1, VoiceActorLanguage.GERMAN).getOrThrow())

        answerSections(null)
        assertIs<AppError.NotFound>(remote.sections(1, VoiceActorLanguage.GERMAN).exceptionOrNull())
    }

    /** The Setting has the languages of AniList, by its names. */
    @Test
    fun everyVoiceActorLanguageIsOneOfAniLists() {
        assertEquals(
            StaffLanguage.entries.map { it.name }.filterNot { it.startsWith("UNKNOWN") }.toSet(),
            VoiceActorLanguage.entries.map { it.name }.toSet(),
        )
    }

    private fun answerSections(media: MediaSectionsQuery.Media?) =
        client.enqueueTestResponse(MediaSectionsQuery(1, StaffLanguage.GERMAN), MediaSectionsQuery.Data(media))

    private fun staff(id: Int) = StaffCardFields(id, name = null, image = null)

    private fun person(kind: PersonKind, id: Int) = PersonCard(kind, id, PersonName())

    private fun related(relation: ApiMediaRelation, type: ApiMediaType = ApiMediaType.ANIME) = MediaSectionsQuery.Edge2(
        relation,
        MediaSectionsQuery.Node2("Media", MediaSectionsQuery.StartDate(2026, 4, 1), cardFields.copy(type = type)),
    )

    private fun answer(media: MediaTopQuery.Media?) =
        client.enqueueTestResponse(MediaTopQuery(1), MediaTopQuery.Data(media))

    private val card = MediaCard(
        id = 1,
        type = MediaType.ANIME,
        format = null,
        status = null,
        isAdult = false,
        title = MediaTitle(romaji = "Title", english = null, native = null),
        cover = MediaCover(medium = null, large = null, extraLarge = null, color = null),
        episodes = null,
        chapters = null,
        volumes = null,
        startYear = null,
        weightedScore = null,
        genres = emptyList(),
        nextAiringEpisode = null,
    )

    /** [card] in AniList's shape. */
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

    private val empty = MediaTopQuery.Media(
        __typename = "Media",
        synonyms = null,
        bannerImage = null,
        description = null,
        startDate = null,
        endDate = null,
        season = null,
        seasonYear = null,
        duration = null,
        source = null,
        meanScore = null,
        popularity = null,
        favourites = null,
        isFavouriteBlocked = false,
        trailer = null,
        genres = null,
        tags = null,
        studios = null,
        externalLinks = null,
        mediaCardFields = cardFields,
    )

    private val full = empty.copy(
        synonyms = listOf("Other", null),
        bannerImage = "b",
        description = "<i>d</i>",
        startDate = MediaTopQuery.StartDate(2026, 4, 1),
        endDate = MediaTopQuery.EndDate(2026, null, null),
        season = ApiMediaSeason.SPRING,
        seasonYear = 2026,
        duration = 24,
        source = ApiMediaSource.LIGHT_NOVEL,
        meanScore = 84,
        popularity = 125_312,
        favourites = 3_649,
        isFavouriteBlocked = true,
        trailer = MediaTopQuery.Trailer("t", "youtube", "th"),
        tags = listOf(MediaTopQuery.Tag(1, "Food", 90, "About food", false, isGeneralSpoiler = false, isAdult = false)),
        studios = MediaTopQuery.Studios(
            listOf(MediaTopQuery.Edge(isMain = true, MediaTopQuery.Node(2, "Studio", isAnimationStudio = true))),
        ),
        externalLinks = listOf(
            MediaTopQuery.ExternalLink("https://example.com", "Site", ExternalLinkType.STREAMING, "Japanese", true),
        ),
    )
}
