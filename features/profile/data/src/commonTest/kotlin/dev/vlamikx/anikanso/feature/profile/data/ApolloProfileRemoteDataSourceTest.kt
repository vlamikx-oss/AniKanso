// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.profile.data

import com.apollographql.apollo.ApolloClient
import com.apollographql.apollo.annotations.ApolloExperimental
import com.apollographql.apollo.api.Optional
import com.apollographql.apollo.testing.QueueTestNetworkTransport
import com.apollographql.apollo.testing.enqueueTestNetworkError
import com.apollographql.apollo.testing.enqueueTestResponse
import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.model.FavouriteKind
import dev.vlamikx.anikanso.core.network.graphql.fragment.CharacterCardFields
import dev.vlamikx.anikanso.core.network.graphql.fragment.MediaCardFields
import dev.vlamikx.anikanso.core.network.graphql.fragment.StaffCardFields
import dev.vlamikx.anikanso.core.network.graphql.type.MediaFormat
import dev.vlamikx.anikanso.core.network.graphql.type.MediaListStatus
import dev.vlamikx.anikanso.core.network.graphql.type.MediaType
import dev.vlamikx.anikanso.core.network.graphql.type.ScoreFormat
import dev.vlamikx.anikanso.feature.profile.data.graphql.ToggleFavouriteMutation
import dev.vlamikx.anikanso.feature.profile.data.graphql.UpdateFavouriteOrderMutation
import dev.vlamikx.anikanso.feature.profile.data.graphql.ViewerFavouritesQuery
import dev.vlamikx.anikanso.feature.profile.data.graphql.ViewerStatsQuery
import dev.vlamikx.anikanso.feature.profile.data.graphql.fragment.FavouriteMediaFields
import dev.vlamikx.anikanso.feature.profile.data.graphql.fragment.FavouritePages
import dev.vlamikx.anikanso.feature.profile.domain.Favourite
import dev.vlamikx.anikanso.feature.profile.domain.StatsGroup
import dev.vlamikx.anikanso.feature.profile.domain.StatsTag
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import dev.vlamikx.anikanso.core.model.ScoreFormat as ModelScoreFormat

/** What the Feature makes of AniList's answers, which Apollo's test transport gives (ADR-0078). */
// Apollo's test transport is experimental. Every opt-in is allowed where an API needs it (ADR-0014).
@OptIn(ApolloExperimental::class)
class ApolloProfileRemoteDataSourceTest {

    private val client = ApolloClient.Builder().networkTransport(QueueTestNetworkTransport()).build()
    private val remote = ApolloProfileRemoteDataSource(client)

    @Test
    fun givesEveryListOfAnimeWithTheMinutesWatched() = runTest {
        answer(ViewerStatsQuery.Statistics(anime, noManga))

        val expected = stats(animeTitles = 258)
        val animeStats = expected.anime.copy(tags = listOf(group(StatsTag(1, "Tag", isAdult = true))))
        assertEquals(ViewerStats(viewerId = 7, expected.copy(anime = animeStats)), remote.stats().getOrThrow())
    }

    @Test
    fun countsMangaInChaptersRead() = runTest {
        val score = ViewerStatsQuery.Score1(score = 90, count = 3, meanScore = 91.5, chaptersRead = 412)
        answer(ViewerStatsQuery.Statistics(anime, noManga.copy(count = 3, chaptersRead = 412, scores = listOf(score))))

        val manga = remote.stats().getOrThrow().stats.manga

        assertEquals(412, manga.chaptersRead)
        assertEquals(listOf(StatsGroup(90, titles = 3, meanScore = 91.5, amount = 412)), manga.scores)
    }

    @Test
    fun saysInWhichScoreFormatTheScoresWereCounted() = runTest {
        val cases = mapOf(ScoreFormat.POINT_3 to ModelScoreFormat.POINT_3, null to ModelScoreFormat.POINT_10)
        for ((format, expected) in cases) {
            answer(ViewerStatsQuery.Statistics(anime, noManga), format)
            assertEquals(expected, remote.stats().getOrThrow().stats.scoreFormat)
        }
    }

    @Test
    fun leavesOutGroupsWithoutAKeyTheAppKnows() = runTest {
        answer(
            ViewerStatsQuery.Statistics(
                anime.copy(
                    lengths = listOf(null, ViewerStatsQuery.Length(null, 1, 0.0, 0)),
                    formats = listOf(ViewerStatsQuery.Format(MediaFormat.UNKNOWN__, 1, 0.0, 0)),
                    genres = null,
                ),
                noManga,
            ),
        )

        val stats = remote.stats().getOrThrow().stats.anime

        assertEquals(emptyList(), stats.lengths)
        assertEquals(emptyList(), stats.formats)
        assertEquals(emptyList(), stats.genres)
    }

    @Test
    fun anAnswerWithoutTheTotalsIsAFailureAndNotAnEmptyLibrary() = runTest {
        for (statistics in listOf(null, ViewerStatsQuery.Statistics(anime, manga = null))) {
            answer(statistics)
            assertIs<AppError.NotFound>(remote.stats().exceptionOrNull())
        }
    }

    @Test
    fun failsWithAnAppError() = runTest {
        client.enqueueTestNetworkError()

        assertIs<AppError.Network>(remote.stats().exceptionOrNull())
    }

    @Test
    fun givesAPageOfEachKindThatIsAskedFor() = runTest {
        val query =
            ViewerFavouritesQuery(1, anime = true, manga = false, characters = true, staff = true, studios = true)
        client.enqueueTestResponse(
            query,
            ViewerFavouritesQuery.Data(viewer(favourites)),
        )

        val asked = setOf(FavouriteKind.ANIME, FavouriteKind.CHARACTER, FavouriteKind.STAFF, FavouriteKind.STUDIO)
        val pages = remote.favourites(asked, page = 1).getOrThrow()

        assertEquals(7, pages.viewerId)
        assertEquals(
            mapOf(
                // Media of a type the app doesn't know, and what AniList leaves out, are not there.
                FavouriteKind.ANIME to FetchedFavourites(
                    listOf(FetchedFavourite(Favourite.Media(mediaCard(1)), order = 17)),
                    hasNextPage = true,
                ),
                FavouriteKind.CHARACTER to
                    FetchedFavourites(
                        listOf(FetchedFavourite(favourite(FavouriteKind.CHARACTER, 2), order = 3)),
                        hasNextPage = false,
                    ),
                FavouriteKind.STAFF to
                    FetchedFavourites(
                        listOf(FetchedFavourite(favourite(FavouriteKind.STAFF, 3), order = null)),
                        hasNextPage = true,
                    ),
                // An empty page is the last one, though AniList says otherwise.
                FavouriteKind.STUDIO to FetchedFavourites(emptyList(), hasNextPage = false),
            ),
            pages.pages,
        )
    }

    @Test
    fun aKindThatDoesNotSayWhatItHasIsLeftOut() = runTest {
        val query =
            ViewerFavouritesQuery(1, anime = false, manga = false, characters = true, staff = true, studios = false)
        val partial = favourites.copy(
            anime = null,
            characters = favourites.characters?.copy(edges = null),
            staff = favourites.staff?.copy(pageInfo = null),
            studios = null,
        )
        client.enqueueTestResponse(query, ViewerFavouritesQuery.Data(viewer(partial)))

        val kinds = setOf(FavouriteKind.CHARACTER, FavouriteKind.STAFF)

        assertEquals(emptyMap(), remote.favourites(kinds, page = 1).getOrThrow().pages)
    }

    @Test
    fun anAnswerWithoutTheFavouritesIsAFailure() = runTest {
        val query =
            ViewerFavouritesQuery(2, anime = false, manga = true, characters = false, staff = false, studios = false)
        client.enqueueTestResponse(
            query,
            ViewerFavouritesQuery.Data(ViewerFavouritesQuery.Viewer(id = 7, favourites = null)),
        )

        assertIs<AppError.NotFound>(remote.favourites(setOf(FavouriteKind.MANGA), page = 2).exceptionOrNull())
    }

    @Test
    fun aToggleNamesTheOneOfItsKindAndGivesTheFirstPage() = runTest {
        val mutations = mapOf(
            FavouriteKind.CHARACTER to toggle(characterId = Optional.present(2), characters = true),
            FavouriteKind.STUDIO to toggle(studioId = Optional.present(2), studios = true),
        )
        val answers = mapOf(
            FavouriteKind.CHARACTER to
                FetchedFavourites(
                    listOf(FetchedFavourite(favourite(FavouriteKind.CHARACTER, 2), order = 3)),
                    hasNextPage = false,
                ),
            FavouriteKind.STUDIO to FetchedFavourites(emptyList(), hasNextPage = false),
        )
        for ((kind, mutation) in mutations) {
            client.enqueueTestResponse(
                mutation,
                ToggleFavouriteMutation.Data(ToggleFavouriteMutation.ToggleFavourite("", favourites)),
            )

            assertEquals(answers[kind], remote.toggleFavourite(kind, 2).getOrThrow())
        }
    }

    @Test
    fun aToggleWithoutAnAnswerIsAFailure() = runTest {
        val mutation = toggle(animeId = Optional.present(2), anime = true)
        client.enqueueTestResponse(mutation, ToggleFavouriteMutation.Data(ToggleFavourite = null))

        assertIs<AppError.NotFound>(remote.toggleFavourite(FavouriteKind.ANIME, 2).exceptionOrNull())
    }

    @Test
    fun anOrderNamesEveryOneOfItsKindWithItsPlace() = runTest {
        val ids = Optional.present(listOf(5, 2, 9))
        val order = Optional.present(listOf(0, 1, 2))
        val mutations = mapOf(
            FavouriteKind.ANIME to UpdateFavouriteOrderMutation(animeIds = ids, animeOrder = order),
            FavouriteKind.MANGA to UpdateFavouriteOrderMutation(mangaIds = ids, mangaOrder = order),
            FavouriteKind.CHARACTER to UpdateFavouriteOrderMutation(characterIds = ids, characterOrder = order),
            FavouriteKind.STAFF to UpdateFavouriteOrderMutation(staffIds = ids, staffOrder = order),
            FavouriteKind.STUDIO to UpdateFavouriteOrderMutation(studioIds = ids, studioOrder = order),
        )
        for ((kind, mutation) in mutations) {
            client.enqueueTestResponse(
                mutation,
                UpdateFavouriteOrderMutation.Data(UpdateFavouriteOrderMutation.UpdateFavouriteOrder("Favourites")),
            )

            assertEquals(Result.success(Unit), remote.reorderFavourites(kind, listOf(5, 2, 9)))
        }

        val anime = mutations.getValue(FavouriteKind.ANIME)
        client.enqueueTestResponse(anime, UpdateFavouriteOrderMutation.Data(UpdateFavouriteOrder = null))
        assertIs<AppError.NotFound>(remote.reorderFavourites(FavouriteKind.ANIME, listOf(5, 2, 9)).exceptionOrNull())
    }

    private fun toggle(
        animeId: Optional<Int?> = Optional.absent(),
        characterId: Optional<Int?> = Optional.absent(),
        studioId: Optional<Int?> = Optional.absent(),
        anime: Boolean = false,
        characters: Boolean = false,
        studios: Boolean = false,
    ) = ToggleFavouriteMutation(
        animeId = animeId,
        characterId = characterId,
        studioId = studioId,
        page = 1,
        anime = anime,
        manga = false,
        characters = characters,
        staff = false,
        studios = studios,
    )

    private fun viewer(pages: FavouritePages) =
        ViewerFavouritesQuery.Viewer(id = 7, ViewerFavouritesQuery.Favourites("", pages))

    private fun answer(statistics: ViewerStatsQuery.Statistics?, format: ScoreFormat? = ScoreFormat.POINT_100) =
        client.enqueueTestResponse(
            ViewerStatsQuery(),
            ViewerStatsQuery.Data(
                ViewerStatsQuery.Viewer(
                    id = 7,
                    mediaListOptions = format?.let { ViewerStatsQuery.MediaListOptions(it) },
                    statistics = statistics,
                ),
            ),
        )

    /** The same as [stats] has, in AniList's shape. */
    private val anime = ViewerStatsQuery.Anime(
        count = 258,
        meanScore = 76.41,
        standardDeviation = 14.7,
        minutesWatched = 78_350,
        episodesWatched = 3_152,
        chaptersRead = 0,
        volumesRead = 0,
        scores = listOf(ViewerStatsQuery.Score(85, 2, 80.5, 48)),
        lengths = listOf(ViewerStatsQuery.Length("7-16", 2, 80.5, 48)),
        statuses = listOf(ViewerStatsQuery.Status(MediaListStatus.CURRENT, 2, 80.5, 48)),
        formats = listOf(ViewerStatsQuery.Format(MediaFormat.TV, 2, 80.5, 48)),
        countries = listOf(ViewerStatsQuery.Country("JP", 2, 80.5, 48)),
        releaseYears = listOf(ViewerStatsQuery.ReleaseYear(2020, 2, 80.5, 48)),
        startYears = listOf(ViewerStatsQuery.StartYear(2021, 2, 80.5, 48)),
        genres = listOf(ViewerStatsQuery.Genre("Drama", 2, 80.5, 48)),
        tags = listOf(ViewerStatsQuery.Tag(ViewerStatsQuery.Tag1(1, "Tag", isAdult = true), 2, 80.5, 48)),
        staff = listOf(ViewerStatsQuery.Staff(staff, 2, 80.5, 48)),
        voiceActors = listOf(ViewerStatsQuery.VoiceActor(voiceActor, 2, 80.5, 48)),
        studios = listOf(ViewerStatsQuery.Studio(ViewerStatsQuery.Studio1(4, "Studio"), 2, 80.5, 48)),
    )

    private val staff
        get() = ViewerStatsQuery.Staff1(2, ViewerStatsQuery.Name("Staff"), ViewerStatsQuery.Image("s"))

    private val voiceActor
        get() = ViewerStatsQuery.VoiceActor1(3, ViewerStatsQuery.Name1("Voice"), image = null)

    private val noManga = ViewerStatsQuery.Manga(
        count = 0,
        meanScore = 0.0,
        standardDeviation = 0.0,
        minutesWatched = 0,
        episodesWatched = 0,
        chaptersRead = 0,
        volumesRead = 0,
        scores = emptyList(),
        lengths = emptyList(),
        statuses = emptyList(),
        formats = emptyList(),
        countries = emptyList(),
        releaseYears = emptyList(),
        startYears = emptyList(),
        genres = emptyList(),
        tags = emptyList(),
        staff = emptyList(),
    )

    private val favourites = FavouritePages(
        anime = FavouritePages.Anime(
            __typename = "",
            favouriteMediaFields = FavouriteMediaFields(
                pageInfo = FavouriteMediaFields.PageInfo(hasNextPage = true),
                edges = listOf(
                    FavouriteMediaFields.Edge(17, FavouriteMediaFields.Node("", mediaFields(1, MediaType.ANIME))),
                    FavouriteMediaFields.Edge(18, FavouriteMediaFields.Node("", mediaFields(2, MediaType.UNKNOWN__))),
                    FavouriteMediaFields.Edge(19, node = null),
                    null,
                ),
            ),
        ),
        manga = null,
        characters = FavouritePages.Characters(
            pageInfo = FavouritePages.PageInfo(hasNextPage = false),
            edges = listOf(
                FavouritePages.Edge(
                    favouriteOrder = 3,
                    node = FavouritePages.Node(
                        __typename = "",
                        characterCardFields = CharacterCardFields(
                            id = 2,
                            name = CharacterCardFields.Name(null, null, null, full = "CHARACTER 2", native = null),
                            image = null,
                        ),
                    ),
                ),
            ),
        ),
        staff = FavouritePages.Staff(
            pageInfo = FavouritePages.PageInfo1(hasNextPage = true),
            edges = listOf(
                FavouritePages.Edge1(
                    favouriteOrder = null,
                    node = FavouritePages.Node1(
                        __typename = "",
                        staffCardFields = StaffCardFields(
                            id = 3,
                            name = StaffCardFields.Name(null, null, null, full = "STAFF 3", native = null),
                            image = null,
                        ),
                    ),
                ),
            ),
        ),
        studios = FavouritePages.Studios(
            pageInfo = FavouritePages.PageInfo2(hasNextPage = true),
            edges = emptyList(),
        ),
    )

    private fun mediaFields(id: Int, type: MediaType) = MediaCardFields(
        id = id,
        type = type,
        format = null,
        status = null,
        isAdult = false,
        title = MediaCardFields.Title(romaji = "Title $id", english = null, native = null),
        coverImage = null,
        episodes = null,
        chapters = null,
        volumes = null,
        startDate = null,
        weightedScore = null,
        genres = null,
        nextAiringEpisode = null,
    )
}
