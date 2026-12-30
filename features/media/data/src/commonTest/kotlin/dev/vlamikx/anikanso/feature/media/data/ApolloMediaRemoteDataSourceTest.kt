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
import dev.vlamikx.anikanso.core.model.MediaListStatus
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
import dev.vlamikx.anikanso.core.network.toMediaCard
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
import dev.vlamikx.anikanso.feature.media.domain.RankingKind
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import dev.vlamikx.anikanso.core.network.graphql.type.CharacterRole as ApiCharacterRole
import dev.vlamikx.anikanso.core.network.graphql.type.MediaListStatus as ApiMediaListStatus
import dev.vlamikx.anikanso.core.network.graphql.type.MediaRankType as ApiMediaRankType
import dev.vlamikx.anikanso.core.network.graphql.type.MediaRelation as ApiMediaRelation
import dev.vlamikx.anikanso.core.network.graphql.type.MediaSeason as ApiMediaSeason
import dev.vlamikx.anikanso.core.network.graphql.type.MediaSource as ApiMediaSource
import dev.vlamikx.anikanso.core.network.graphql.type.MediaType as ApiMediaType

/** What the Feature makes of AniList's answers, which Apollo's test transport gives (ADR-0078). */
// Apollo's test transport is experimental. Every opt-in is allowed where an API needs it (ADR-0014).
@OptIn(ApolloExperimental::class)
class ApolloMediaRemoteDataSourceTest {

    private val client = ApolloClient.Builder().networkTransport(QueueTestNetworkTransport()).build()
    private val remote = ApolloMediaRemoteDataSource(client, animeThemes = client)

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
                MediaSectionsQuery.Characters("CharacterConnection", characters),
                MediaSectionsQuery.Staff("StaffConnection", staff),
                MediaSectionsQuery.Relations("MediaConnection", relations),
                MediaSectionsQuery.Recommendations("RecommendationConnection", recommendations),
                stats,
                rankings,
            ),
        )

        val expected =
            FetchedSections(fetchedCharacters, fetchedStaff, fetchedRelations, fetchedRecommendations, fetchedStats)
        assertEquals(expected, remote.sections(1, VoiceActorLanguage.GERMAN).getOrThrow())
    }

    @Test
    fun givesALaterPageOfOneListLikeTheFirst() = runTest {
        // The title comes too: someone who followed a link to the list has never seen it.
        val owner = cardFields.toMediaCard()

        client.enqueueTestResponse(
            MediaCharactersQuery(1, StaffLanguage.GERMAN, 2),
            MediaCharactersQuery.Data(
                MediaCharactersQuery.Media(
                    "Media",
                    MediaCharactersQuery.Characters("CharacterConnection", characters),
                    cardFields,
                ),
            ),
        )
        assertEquals(
            fetchedCharacters.copy(owner = owner),
            remote.characters(1, VoiceActorLanguage.GERMAN, page = 2).getOrThrow(),
        )

        client.enqueueTestResponse(
            MediaStaffQuery(1, 2),
            MediaStaffQuery.Data(
                MediaStaffQuery.Media("Media", MediaStaffQuery.Staff("StaffConnection", staff), cardFields),
            ),
        )
        assertEquals(fetchedStaff.copy(owner = owner), remote.staff(1, page = 2).getOrThrow())

        client.enqueueTestResponse(
            MediaRelationsQuery(1),
            MediaRelationsQuery.Data(
                MediaRelationsQuery.Media(
                    "Media",
                    MediaRelationsQuery.Relations("MediaConnection", relations),
                    cardFields,
                ),
            ),
        )
        val allRelations = FetchedPage(fetchedRelations, hasNextPage = false, owner)
        assertEquals(allRelations, remote.relations(1).getOrThrow())

        client.enqueueTestResponse(
            MediaRecommendationsQuery(1, 2),
            MediaRecommendationsQuery.Data(
                MediaRecommendationsQuery.Media(
                    "Media",
                    MediaRecommendationsQuery.Recommendations("RecommendationConnection", recommendations),
                    cardFields,
                ),
            ),
        )
        assertEquals(fetchedRecommendations.copy(owner = owner), remote.recommendations(1, page = 2).getOrThrow())
    }

    @Test
    fun aListThatCannotBeFetchedFailsWithAnAppError() = runTest {
        client.enqueueTestNetworkError()
        assertIs<AppError.Network>(remote.recommendations(1, page = 2).exceptionOrNull())

        client.enqueueTestResponse(MediaStaffQuery(1, 1), MediaStaffQuery.Data(null))
        assertIs<AppError.NotFound>(remote.staff(1, page = 1).exceptionOrNull())
    }

    @Test
    fun sectionsThatAreMissingAreEmptyAndAMissingMediaIsNotFound() = runTest {
        answerSections(MediaSectionsQuery.Media(null, null, null, null, null, null))
        val none = FetchedSections(emptyPage(), emptyPage(), emptyList(), emptyPage(), StoredStats())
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

    /** With what AniList leaves out and what the app doesn't know, which are no values. */
    private val stats = MediaSectionsQuery.Stats(
        statusDistribution = listOf(
            MediaSectionsQuery.StatusDistribution(ApiMediaListStatus.CURRENT, 3),
            null,
            MediaSectionsQuery.StatusDistribution(ApiMediaListStatus.PAUSED, null),
            MediaSectionsQuery.StatusDistribution(ApiMediaListStatus.UNKNOWN__, 5),
        ),
        scoreDistribution = listOf(
            MediaSectionsQuery.ScoreDistribution(80, 2),
            null,
            MediaSectionsQuery.ScoreDistribution(null, 1),
        ),
    )
    private val rankings = listOf(
        MediaSectionsQuery.Ranking(3, ApiMediaRankType.RATED, allTime = true, season = null, year = null),
        null,
        MediaSectionsQuery.Ranking(1, ApiMediaRankType.POPULAR, allTime = null, ApiMediaSeason.FALL, 2026),
        MediaSectionsQuery.Ranking(2, ApiMediaRankType.UNKNOWN__, allTime = true, season = null, year = null),
    )
    private val fetchedStats = StoredStats(
        statuses = mapOf(MediaListStatus.CURRENT to 3, MediaListStatus.PAUSED to 0),
        scores = mapOf(80 to 2),
        rankings = listOf(
            StoredRanking(3, RankingKind.RATED, isAllTime = true),
            StoredRanking(1, RankingKind.POPULAR, isAllTime = false, MediaSeason.FALL, 2026),
        ),
    )

    private val characters = CharacterPageFields(
        pageInfo = CharacterPageFields.PageInfo(hasNextPage = true),
        edges = listOf(
            null,
            CharacterPageFields.Edge(
                ApiCharacterRole.MAIN,
                listOf(null) + listOf(5, 6).map { CharacterPageFields.VoiceActor("Staff", staff(it)) },
                CharacterPageFields.Node("Character", CharacterCardFields(1, name = null, image = null)),
            ),
            CharacterPageFields.Edge(
                ApiCharacterRole.UNKNOWN__,
                voiceActors = null,
                CharacterPageFields.Node("Character", CharacterCardFields(2, name = null, image = null)),
            ),
            CharacterPageFields.Edge(ApiCharacterRole.MAIN, voiceActors = null, node = null),
        ),
    )
    private val fetchedCharacters = FetchedPage(
        listOf(
            FetchedCharacter(person(PersonKind.CHARACTER, 1), CharacterRole.MAIN, person(PersonKind.STAFF, 5)),
            FetchedCharacter(person(PersonKind.CHARACTER, 2), role = null, voiceActor = null),
        ),
        hasNextPage = true,
    )

    private val staff = StaffPageFields(
        pageInfo = null,
        edges = listOf("Director", " ").map { StaffPageFields.Edge(it, StaffPageFields.Node("Staff", staff(5))) },
    )
    private val fetchedStaff = FetchedPage(
        listOf("Director", null).map { FetchedStaff(person(PersonKind.STAFF, 5), it) },
        hasNextPage = false,
    )

    private val relations = RelationFields(
        listOf(
            related(ApiMediaRelation.PREQUEL),
            related(ApiMediaRelation.UNKNOWN__),
            related(ApiMediaRelation.PREQUEL, ApiMediaType.UNKNOWN__),
        ),
    )
    private val fetchedRelations = listOf(MediaRelation.PREQUEL, MediaRelation.OTHER)
        .map { FetchedRelation(card, it, FetchedDate(2026, 4, 1)) }

    private fun related(relation: ApiMediaRelation, type: ApiMediaType = ApiMediaType.ANIME) = RelationFields.Edge(
        relation,
        RelationFields.Node("Media", RelationFields.StartDate(2026, 4, 1), cardFields.copy(type = type)),
    )

    /** AniList keeps a Recommendation whose media was deleted. */
    private val recommendations = RecommendationPageFields(
        pageInfo = RecommendationPageFields.PageInfo(hasNextPage = true),
        nodes = listOf(
            null,
            RecommendationPageFields.Node(rating = 9, mediaRecommendation = null),
            RecommendationPageFields.Node(rating = 8, recommended()),
            RecommendationPageFields.Node(rating = null, recommended()),
            RecommendationPageFields.Node(rating = 7, recommended(ApiMediaType.UNKNOWN__)),
        ),
    )
    private val fetchedRecommendations =
        FetchedPage(listOf(8, 0).map { FetchedRecommendation(card, it) }, hasNextPage = true)

    private fun recommended(type: ApiMediaType = ApiMediaType.ANIME) =
        RecommendationPageFields.MediaRecommendation("Media", cardFields.copy(type = type))

    private fun <T> emptyPage() = FetchedPage<T>(emptyList(), hasNextPage = false)

    private fun answer(media: MediaTopQuery.Media?) =
        client.enqueueTestResponse(MediaTopQuery(1), MediaTopQuery.Data(media))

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
