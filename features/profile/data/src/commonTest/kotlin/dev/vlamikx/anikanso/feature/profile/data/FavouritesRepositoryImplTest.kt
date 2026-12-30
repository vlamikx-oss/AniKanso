// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.profile.data

import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.common.Cached
import dev.vlamikx.anikanso.core.common.Lane
import dev.vlamikx.anikanso.core.model.FavouriteKind.ANIME
import dev.vlamikx.anikanso.core.model.FavouriteKind.CHARACTER
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.StaffNameLanguage
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.feature.profile.domain.Favourite
import dev.vlamikx.anikanso.feature.profile.domain.FavouritesPage
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.milliseconds

/** What a tab and Profile's strip read, on real Room and the virtual clock. */
@OptIn(ExperimentalCoroutinesApi::class) // Moving the virtual time.
class FavouritesRepositoryImplTest {

    @Test
    fun aKindThatWasNeverFetchedIsFetchedInTheNowLane() = runFavouritesTest {
        val answer = remote.enqueueLateFavourites()

        repository.favourites(CHARACTER).test {
            assertEquals(Cached.Loading, awaitItem())
            assertNull(repository.stored(CHARACTER).first())

            answer.complete(Result.success(favouritesOf(CHARACTER to listOf(2, 1))))

            val page = awaitContent { !it.refreshing }.value
            assertEquals(
                FavouritesPage(
                    items = listOf(favourite(CHARACTER, 2), favourite(CHARACTER, 1)),
                    isComplete = true,
                    titleLanguage = TitleLanguage.ENGLISH,
                    nameLanguage = StaffNameLanguage.ROMAJI,
                ),
                page,
            )
        }
        assertEquals(listOf(asked(setOf(CHARACTER), lane = Lane.Now)), remote.calls)
    }

    @Test
    fun aKindIsFetchedAgainOnlyPastItsTtlOrWhenAsked() = runFavouritesTest {
        fetchAll()
        scope.advanceTimeBy(7.days - 1.milliseconds)
        repository.favourites(ANIME).test {
            assertEquals(listOf(1, 2), awaitContent { !it.refreshing }.value.ids)
            scope.advanceUntilIdle()
            expectNoEvents()
        }
        assertEquals(1, remote.calls.size)

        answer(ANIME to listOf(3))
        repository.favourites(ANIME, refresh = true).test {
            assertEquals(listOf(3), awaitContent { !it.refreshing }.value.ids)
        }
        scope.advanceTimeBy(7.days)
        val answer = remote.enqueueLateFavourites()
        repository.favourites(ANIME).test {
            assertEquals(listOf(3), awaitContent { it.refreshing }.value.ids)
            answer.complete(Result.success(favouritesOf(ANIME to listOf(4))))
            assertEquals(listOf(4), awaitContent { !it.refreshing }.value.ids)
        }
        assertEquals(List(2) { asked(setOf(ANIME), lane = Lane.Now) }, remote.calls.drop(1))
    }

    @Test
    fun theFirstTimeEachPageShowsAsItComes() = runFavouritesTest {
        answer(ANIME to listOf(1), more = setOf(ANIME))
        val rest = remote.enqueueLateFavourites()

        repository.favourites(ANIME).test {
            val start = awaitContent { true }
            assertEquals(listOf(1), start.value.ids)
            assertEquals(false, start.value.isComplete)
            assertEquals(true, start.refreshing)

            rest.complete(Result.success(favouritesOf(ANIME to listOf(2))))

            val whole = awaitContent { !it.refreshing }.value
            assertEquals(listOf(1, 2), whole.ids)
            assertEquals(true, whole.isComplete)
        }
    }

    @Test
    fun aListWhoseRestFailedSaysSoAndIsFetchedAgainByTheNextVisit() = runFavouritesTest {
        val error = AppError.Network()
        answer(ANIME to listOf(1), more = setOf(ANIME))
        remote.enqueueFavourites(Result.failure(error))
        repository.favourites(ANIME).test {
            val start = awaitContent { !it.refreshing }
            assertEquals(error, start.failure)
            assertEquals(false, start.value.isComplete)
        }

        answer(ANIME to listOf(1), more = setOf(ANIME))
        answer(ANIME to listOf(2))
        repository.favourites(ANIME).test {
            assertEquals(listOf(1, 2), awaitContent { !it.refreshing }.value.ids)
        }
    }

    @Test
    fun aFailureKeepsWhatIsStored() = runFavouritesTest {
        fetchAll()
        val error = AppError.NotAnswering()
        remote.enqueueFavourites(Result.failure(error))

        repository.favourites(ANIME, refresh = true).test {
            val kept = awaitContent { !it.refreshing }
            assertEquals(listOf(1, 2), kept.value.ids)
            assertEquals(error, kept.failure)
        }
    }

    @Test
    fun nobodysFavouritesAreAskedForAndALogoutTakesThemAway() = runFavouritesTest {
        fetchAll()

        repository.favourites(ANIME).test {
            awaitContent { !it.refreshing }
            database.sessionDataDao().wipe()
            scope.advanceUntilIdle()
            assertEquals(Cached.Loading, expectMostRecentItem())
        }
        assertEquals(1, remote.calls.size)
        assertNull(repository.stored(ANIME).first())
    }

    @Test
    fun turningAdultContentOnShowsTheAdultOnesAtOnceInTheirPlace() = runFavouritesTest {
        val page = listOf(1, 2, 3).map {
            FetchedFavourite(Favourite.Media(mediaCard(it, isAdult = it == 1)), order = it)
        }
        remote.enqueueFavourites(
            Result.success(
                ViewerFavourites(testViewer.id, mapOf(ANIME to FetchedFavourites(page, hasNextPage = false))),
            ),
        )
        repository.favourites(ANIME).test {
            assertEquals(listOf(2, 3), awaitContent { !it.refreshing }.value.ids)

            database.viewerWriteDao().setDisplayAdultContent(testViewer.id, shown = true)

            assertEquals(listOf(1, 2, 3), awaitContent { true }.value.ids)
        }
    }

    @Test
    fun theStripHasTheFirstAnimeAndAsksForNothing() = runFavouritesTest {
        assertEquals(emptyList(), repository.firstAnime(count = 2).first())
        database.catalogueDao().upsert(
            media = listOf(1, 2, 3, 4).map {
                mediaCard(
                    it,
                    if (it ==
                        4
                    ) {
                        MediaType.MANGA
                    } else {
                        MediaType.ANIME
                    },
                    isAdult = it == 3,
                )
            },
        )
        database.favouriteWriteDao().replace(ANIME, listOf(3, 2, 1), fetchedAt = null)

        assertEquals(listOf(2, 1), repository.firstAnime(count = 2).first().map { it.id })
        assertEquals(listOf(2), repository.firstAnime(count = 1).first().map { it.id })
        assertEquals(emptyList(), remote.calls)
    }

    /** Waits for content that is [wanted]. The new rows and the end of the fetch arrive one after the other. */
    private suspend fun ReceiveTurbine<Cached<FavouritesPage>>.awaitContent(
        wanted: (Cached.Content<FavouritesPage>) -> Boolean,
    ): Cached.Content<FavouritesPage> {
        while (true) {
            val state = awaitItem()
            if (state is Cached.Content && wanted(state)) return state
        }
    }
}
