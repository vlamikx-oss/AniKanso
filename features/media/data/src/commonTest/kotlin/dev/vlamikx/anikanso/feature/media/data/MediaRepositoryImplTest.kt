// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.media.data

import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.common.Cached
import dev.vlamikx.anikanso.core.common.Lane
import dev.vlamikx.anikanso.core.database.AppDatabase
import dev.vlamikx.anikanso.core.database.MediaDetailEntity
import dev.vlamikx.anikanso.core.database.StoredLink
import dev.vlamikx.anikanso.core.database.StoredStudio
import dev.vlamikx.anikanso.core.database.StoredTag
import dev.vlamikx.anikanso.core.database.ViewerEntity
import dev.vlamikx.anikanso.core.database.inMemoryAppDatabase
import dev.vlamikx.anikanso.core.model.MediaCard
import dev.vlamikx.anikanso.core.model.MediaCover
import dev.vlamikx.anikanso.core.model.MediaFormat
import dev.vlamikx.anikanso.core.model.MediaSeason
import dev.vlamikx.anikanso.core.model.MediaSource
import dev.vlamikx.anikanso.core.model.MediaStatus
import dev.vlamikx.anikanso.core.model.MediaTitle
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.PartialDate
import dev.vlamikx.anikanso.core.model.ScoreFormat
import dev.vlamikx.anikanso.core.model.Season
import dev.vlamikx.anikanso.core.model.StaffNameLanguage
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.core.testing.TestDispatcherProvider
import dev.vlamikx.anikanso.core.testing.TestStart
import dev.vlamikx.anikanso.core.testing.testClock
import dev.vlamikx.anikanso.feature.media.data.ScriptedMediaRemoteDataSource.Call
import dev.vlamikx.anikanso.feature.media.domain.MediaLink
import dev.vlamikx.anikanso.feature.media.domain.MediaPage
import dev.vlamikx.anikanso.feature.media.domain.MediaStudio
import dev.vlamikx.anikanso.feature.media.domain.MediaTag
import dev.vlamikx.anikanso.feature.media.domain.MediaTop
import dev.vlamikx.anikanso.feature.media.domain.Trailer
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestResult
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds

/** The pages, on real Room and the virtual clock. */
@OptIn(ExperimentalCoroutinesApi::class) // Moving the virtual time.
class MediaRepositoryImplTest {

    private val top = FetchedTop(
        card = card,
        bannerImage = "b",
        duration = 24,
        meanScore = 84,
        popularity = 125_312,
        favourites = 3_649,
    )
    private val shownTop = MediaTop("b", duration = 24, meanScore = 84, popularity = 125_312, favourites = 3_649)
    private val newTop = top.copy(favourites = 4_000)

    @Test
    fun aPageOfNothingStoredIsFetchedInTheNowLaneAndStored() = runMediaTest {
        val answer = remote.enqueueLateTop()

        repository.page(card.id).test {
            assertEquals(Cached.Loading, awaitItem())

            answer.complete(Result.success(top))

            awaitUntil(Cached.Content(shown(shownTop), refreshing = false))
        }
        assertEquals(listOf<Call>(Call.Top(card.id, Lane.Now, TestStart)), remote.calls)
        assertEquals(TestStart, detail()?.fetchedAt)
        assertEquals(TestStart, detail()?.lastOpenedAt)
    }

    @Test
    fun theCardOfAListShowsAtOnceWhileTheTopIsFetched() = runMediaTest {
        database.catalogueDao().upsert(media = listOf(card))
        val answer = remote.enqueueLateTop()

        repository.page(card.id).test {
            assertEquals(Cached.Content(shown(top = null), refreshing = true), awaitItem())

            answer.complete(Result.success(top))

            awaitUntil(Cached.Content(shown(shownTop), refreshing = false))
        }
    }

    @Test
    fun aVisitWithinADaySendsNothing() = runMediaTest {
        visit(top)
        scope.advanceTimeBy(24.hours - 1.milliseconds)

        repository.page(card.id).test {
            assertEquals(Cached.Content(shown(shownTop), refreshing = false), awaitItem())
            scope.advanceUntilIdle()
            expectNoEvents()
        }
        assertEquals(1, remote.calls.size)
    }

    @Test
    fun aDayLaterThePageShowsWhileItIsFetchedAgain() = runMediaTest {
        visit(top)
        scope.advanceTimeBy(24.hours)
        val answer = remote.enqueueLateTop()

        repository.page(card.id).test {
            assertEquals(Cached.Content(shown(shownTop), refreshing = true), awaitItem())

            answer.complete(Result.success(newTop))

            awaitUntil(Cached.Content(shown(shownTop.copy(favourites = 4_000)), refreshing = false))
        }
        assertEquals(Call.Top(card.id, Lane.Now, TestStart + 24.hours), remote.calls.last())
    }

    @Test
    fun aRefreshAsksAgainHoweverNewThePageIs() = runMediaTest {
        visit(top)
        remote.enqueueTop(Result.success(newTop))

        repository.page(card.id, refresh = true).test {
            awaitUntil(Cached.Content(shown(shownTop.copy(favourites = 4_000)), refreshing = false))
        }
        assertEquals(2, remote.calls.size)
    }

    @Test
    fun openingAPageStampsItWithoutARequest() = runMediaTest {
        visit(top)
        scope.advanceTimeBy(5.hours)

        repository.page(card.id).first()

        assertEquals(TestStart + 5.hours, detail()?.lastOpenedAt)
        assertEquals(TestStart, detail()?.fetchedAt)
    }

    @Test
    fun everyFailureKeepsWhatIsStored() = runMediaTest {
        visit(top)
        for (failure in listOf(AppError.NotFound(), AppError.Network(), ScriptedMediaRemoteDataSource.RefusedToken)) {
            remote.enqueueTop(Result.failure(failure))

            repository.page(card.id, refresh = true).test {
                awaitUntil(Cached.Content(shown(shownTop), refreshing = false, failure = failure))
            }
        }
        assertEquals(TestStart, detail()?.fetchedAt)
    }

    @Test
    fun aFailureWithNothingStoredIsGivenOnAsItIs() = runMediaTest {
        val notFound = AppError.NotFound()
        remote.enqueueTop(Result.failure(notFound))

        repository.page(card.id).test {
            awaitUntil(Cached.Failed(notFound))
        }
    }

    @Test
    fun anAdultPageIsHiddenFromAGuestAndNotAskedForAgain() = runMediaTest {
        val answer = remote.enqueueLateTop()

        repository.page(card.id).test {
            assertEquals(Cached.Loading, awaitItem())

            answer.complete(Result.success(top.copy(card = card.copy(isAdult = true))))

            // Never a page that isn't there, or the title itself, on the way.
            assertEquals(Cached.Content(MediaPage.Hidden, refreshing = true), awaitItem())
            assertEquals(Cached.Content(MediaPage.Hidden, refreshing = false), awaitItem())
        }
        scope.advanceTimeBy(48.hours)
        repository.page(card.id).test {
            assertEquals(Cached.Content(MediaPage.Hidden, refreshing = false), awaitItem())
            scope.advanceUntilIdle()
            expectNoEvents()
        }
        assertEquals(1, remote.calls.size)
    }

    @Test
    fun aHiddenPageOpensByItselfOnceAdultContentIsOn() = runMediaTest {
        val adult = card.copy(isAdult = true)
        logIn(showAdult = false)
        remote.enqueueTop(Result.success(top.copy(card = adult)))

        repository.page(card.id).test {
            awaitUntil(Cached.Content(MediaPage.Hidden, refreshing = false))

            database.viewerWriteDao().setDisplayAdultContent(testViewer.id, shown = true)

            awaitUntil(Cached.Content(shown(shownTop, adult), refreshing = false))

            database.viewerWriteDao().setDisplayAdultContent(testViewer.id, shown = false)

            awaitUntil(Cached.Content(MediaPage.Hidden, refreshing = false))
        }
        assertEquals(1, remote.calls.size)
    }

    @Test
    fun theTitleFollowsTheViewersLanguage() = runMediaTest {
        logIn(showAdult = false)
        remote.enqueueTop(Result.success(top))

        repository.page(card.id).test {
            awaitUntil(Cached.Content(shown(shownTop), refreshing = false))

            database.viewerWriteDao().setTitleLanguage(testViewer.id, TitleLanguage.NATIVE)

            awaitUntil(
                Cached.Content(MediaPage.Shown(card, TitleLanguage.NATIVE, shownTop), refreshing = false),
            )
        }
        assertEquals(1, remote.calls.size)
    }

    @Test
    fun theSectionsGetWhatTheyShowInTheirOrder() = runMediaTest {
        visit(
            top.copy(
                description = "<i>d</i>",
                startDate = FetchedDate(2026, 4, 1),
                endDate = FetchedDate(month = 6),
                season = MediaSeason.SPRING,
                seasonYear = 2026,
                source = MediaSource.MANGA,
                synonyms = listOf("Other"),
                studios = listOf(
                    StoredStudio(1, "Producer", isMain = false, isAnimationStudio = false),
                    StoredStudio(2, "Studio", isMain = true, isAnimationStudio = true),
                ),
                tags = listOf(
                    tag("Low", rank = 20),
                    tag("Unranked", rank = null),
                    tag("High", rank = 90).copy(isGeneralSpoiler = true),
                    tag("Middle", rank = 50).copy(isMediaSpoiler = true),
                ),
                externalLinks = listOf(
                    link("Site", isStreaming = false),
                    link("Stream 1", isStreaming = true),
                    link("Dead", isStreaming = true).copy(isDisabled = true),
                    link("Social", isStreaming = false),
                    link("Stream 2", isStreaming = true),
                ),
            ),
        )

        val expected = shownTop.copy(
            description = "<i>d</i>",
            startDate = PartialDate(2026, 4, 1),
            season = Season(MediaSeason.SPRING, 2026),
            source = MediaSource.MANGA,
            synonyms = listOf("Other"),
            studios = listOf(MediaStudio(2, "Studio")),
            producers = listOf(MediaStudio(1, "Producer")),
            tags = listOf(
                MediaTag("High", 90, "About High", isSpoiler = true),
                MediaTag("Middle", 50, "About Middle", isSpoiler = true),
                MediaTag("Low", 20, "About Low", isSpoiler = false),
                MediaTag("Unranked", null, "About Unranked", isSpoiler = false),
            ),
            links = listOf("Stream 1", "Stream 2", "Site", "Social").map {
                MediaLink("https://example.com/", it, "Thai", isStreaming = it.startsWith("Stream"))
            },
        )
        assertEquals(expected, storedTop())
    }

    @Test
    fun aMangaHasNoSeason() = runMediaTest {
        val manga = card.copy(type = MediaType.MANGA)
        visit(top.copy(card = manga, season = MediaSeason.SPRING, seasonYear = 2026))

        assertNull(storedTop()?.season)
    }

    @Test
    fun aLinkIsAPageOnTheWeb() = runMediaTest {
        val urls = listOf("intent://x", "HTTPS://example.com/", "http://example.com/")
        visit(top.copy(externalLinks = urls.map { link("Site", isStreaming = false).copy(url = it) }))

        assertEquals(urls.drop(1), storedTop()?.links?.map { it.url })
    }

    @Test
    fun aTrailerIsAPageOfYouTubeOrDailymotion() = runMediaTest {
        val trailers = mapOf(
            "youtube" to Trailer("https://www.youtube.com/watch?v=t", "YouTube", "still"),
            "dailymotion" to Trailer("https://www.dailymotion.com/video/t", "Dailymotion", "still"),
            "vimeo" to null,
        )
        for ((site, trailer) in trailers) {
            remote.enqueueTop(Result.success(top.copy(trailer = FetchedTrailer("t", site, "still"))))
            repository.page(card.id, refresh = true).first { it is Cached.Content && !it.refreshing }
            assertEquals(trailer, storedTop()?.trailer)
        }
    }

    @Test
    fun adultTagsAreThereOnlyWhileAdultContentIsOn() = runMediaTest {
        visit(top.copy(tags = listOf(tag("Adult", 90).copy(isAdult = true), tag("Food", 80))))
        assertEquals(listOf("Food"), storedTop()?.tags?.map { it.name })

        logIn(showAdult = false)
        assertEquals(listOf("Food"), storedTop()?.tags?.map { it.name })

        logIn(showAdult = true)
        assertEquals(listOf("Adult", "Food"), storedTop()?.tags?.map { it.name })
    }

    @Test
    fun aCardFromAListDoesNotMakeThePageNewer() = runMediaTest {
        visit(top)
        scope.advanceTimeBy(24.hours)
        val newer = card.copy(weightedScore = 90)
        database.catalogueDao().upsert(media = listOf(newer))
        val answer = remote.enqueueLateTop()

        repository.page(card.id).test {
            assertEquals(Cached.Content(shown(shownTop, newer), refreshing = true), awaitItem())
            answer.complete(Result.failure(AppError.Network()))
            cancelAndIgnoreRemainingEvents()
        }
        assertEquals(2, remote.calls.size)
        assertNotNull(detail())
    }

    /** As after a Sync. Without the reason, the page would seem to load for good. */
    @Test
    fun aCardThatChangesAfterAFailureStillSaysWhyThereIsNoMore() = runMediaTest {
        val offline = AppError.Network()
        val newer = card.copy(weightedScore = 90)
        for (stored in listOf(null, card)) {
            stored?.let { database.catalogueDao().upsert(media = listOf(it)) }
            remote.enqueueTop(Result.failure(offline))
            repository.page(card.id).test {
                awaitUntil(
                    if (stored == null) {
                        Cached.Failed(offline)
                    } else {
                        Cached.Content(shown(top = null), refreshing = false, failure = offline)
                    },
                )

                database.catalogueDao().upsert(media = listOf(newer))

                awaitUntil(Cached.Content(shown(top = null, newer), refreshing = false, failure = offline))
                scope.advanceUntilIdle()
                expectNoEvents()
            }
        }
    }

    @Test
    fun turningAdultContentOnDoesNotRepeatARefresh() = runMediaTest {
        logIn(showAdult = false)
        visit(top)
        remote.enqueueTop(Result.success(newTop))

        repository.page(card.id, refresh = true).test {
            awaitUntil(Cached.Content(shown(shownTop.copy(favourites = 4_000)), refreshing = false))

            database.viewerWriteDao().setDisplayAdultContent(testViewer.id, shown = true)
            scope.advanceUntilIdle()

            expectNoEvents()
        }
        assertEquals(2, remote.calls.size)
    }

    @Test
    fun aCardAloneHasNothingToStamp() = runMediaTest {
        database.catalogueDao().upsert(media = listOf(card))
        remote.enqueueTop(Result.failure(AppError.Network()))

        repository.page(card.id).first { it is Cached.Content && it.failure != null }

        assertNull(detail())
    }

    private fun shown(top: MediaTop?, media: MediaCard = card) = MediaPage.Shown(media, TitleLanguage.ROMAJI, top)

    private fun runMediaTest(test: suspend MediaTest.() -> Unit): TestResult = runTest {
        val database = inMemoryAppDatabase(TestDispatcherProvider(StandardTestDispatcher(testScheduler)))
        val remote = ScriptedMediaRemoteDataSource(testClock())
        MediaTest(this, database, remote, MediaRepositoryImpl(remote, database, testClock())).test()
        database.close()
    }

    private class MediaTest(
        val scope: TestScope,
        val database: AppDatabase,
        val remote: ScriptedMediaRemoteDataSource,
        val repository: MediaRepositoryImpl,
    ) {
        suspend fun logIn(showAdult: Boolean) =
            database.viewerWriteDao().replace(testViewer.copy(displayAdultContent = showAdult))

        /** Opens the page for the first time, which fetches and stores [top]. */
        suspend fun visit(top: FetchedTop) {
            remote.enqueueTop(Result.success(top))
            repository.page(top.card.id).first { it is Cached.Content && !it.refreshing }
        }

        /** The top of the page as someone sees it now. */
        suspend fun storedTop(): MediaTop? =
            ((repository.page(card.id).first() as Cached.Content).value as MediaPage.Shown).top

        suspend fun detail(): MediaDetailEntity? =
            database.catalogueDao().mediaWithDetail(card.id, showAdult = true).first()?.detail

        /** Waits for [expected]: the new row and the end of the fetch arrive one after the other. */
        suspend fun ReceiveTurbine<Cached<MediaPage>>.awaitUntil(expected: Cached<MediaPage>) {
            var state = awaitItem()
            while (state != expected) state = awaitItem()
        }
    }
}

internal val card = MediaCard(
    id = 1,
    type = MediaType.ANIME,
    format = MediaFormat.TV,
    status = MediaStatus.RELEASING,
    isAdult = false,
    title = MediaTitle(romaji = "Tomoshibi", english = "Lantern", native = "灯火"),
    cover = MediaCover(medium = "m", large = "l", extraLarge = "xl", color = "#e4a15d"),
    episodes = 12,
    chapters = null,
    volumes = null,
    startYear = 2026,
    weightedScore = 87,
    genres = listOf("Drama"),
    nextAiringEpisode = null,
)

private fun tag(name: String, rank: Int?) =
    StoredTag(1, name, rank, "About $name", isMediaSpoiler = false, isGeneralSpoiler = false, isAdult = false)

private fun link(site: String, isStreaming: Boolean) =
    StoredLink("https://example.com/", site, isStreaming, "Thai", isDisabled = false)

internal val testViewer = ViewerEntity(
    id = 7,
    name = "Viewer",
    avatarMedium = null,
    avatarLarge = null,
    bannerImage = null,
    siteUrl = null,
    titleLanguage = TitleLanguage.ROMAJI,
    staffNameLanguage = StaffNameLanguage.ROMAJI,
    displayAdultContent = false,
    scoreFormat = ScoreFormat.POINT_100,
    animeCustomLists = emptyList(),
    mangaCustomLists = emptyList(),
    advancedScoringEnabled = false,
    advancedScoringSections = emptyList(),
)
