// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.profile.data

import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.common.Cached
import dev.vlamikx.anikanso.core.common.SyncOutcome
import dev.vlamikx.anikanso.core.common.SyncOutcome.TemporaryFailure
import dev.vlamikx.anikanso.core.common.SyncOutcome.TemporaryFailure.Reason
import dev.vlamikx.anikanso.core.model.FavouriteKind
import dev.vlamikx.anikanso.core.model.FavouriteKind.ANIME
import dev.vlamikx.anikanso.core.model.FavouriteKind.CHARACTER
import dev.vlamikx.anikanso.core.model.FavouriteKind.MANGA
import dev.vlamikx.anikanso.core.model.FavouriteKind.STAFF
import dev.vlamikx.anikanso.core.model.FavouriteKind.STUDIO
import dev.vlamikx.anikanso.core.model.PersonKind
import dev.vlamikx.anikanso.core.testing.TestStart
import dev.vlamikx.anikanso.feature.profile.data.ScriptedProfileRemoteDataSource.Companion.RefusedToken
import dev.vlamikx.anikanso.feature.profile.domain.Favourite
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.advanceTimeBy
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds

/** The Favourites step on a real database, with AniList's answers scripted. */
@OptIn(ExperimentalCoroutinesApi::class) // Moving the virtual time.
class FavouritesSyncStepTest {

    @Test
    fun theFirstSyncAfterALoginFillsEveryKindWithOneRequestInTheLaterLane() = runFavouritesTest {
        answer(*FavouriteKind.entries.map { it to listOf(2, 1) }.toTypedArray())

        assertEquals(60, step.order)
        assertEquals(SyncOutcome.Done, step.run(firstSync))

        assertEquals(listOf(asked(AllKinds)), remote.calls)
        assertEquals(
            FavouriteKind.entries.associateWith {
                if (it ==
                    MANGA
                ) {
                    listOf(MANGA_IDS + 2, MANGA_IDS + 1)
                } else {
                    listOf(2, 1)
                }
            },
            storedIds(),
        )
        assertEquals(AllKinds.associateWith { TestStart }, fetchedAt())
    }

    @Test
    fun aLoginFetchesEveryKindAgainHoweverNew() = runFavouritesTest {
        fetchAll()

        fetchAll()

        assertEquals(2, remote.calls.size)
    }

    @Test
    fun aKindIsFetchedAgainOnceItIsAWeekOld() = runFavouritesTest {
        fetchAll()
        scope.advanceTimeBy(1.days)
        // Someone looked at the staff since.
        answer(STAFF to listOf(3))
        repository.favourites(STAFF, refresh = true).first { it is Cached.Content && !it.refreshing }
        scope.advanceTimeBy(6.days - 1.milliseconds)

        assertEquals(SyncOutcome.Done, step.run(background))
        assertEquals(2, remote.calls.size)

        scope.advanceTimeBy(1.milliseconds)
        answer(ANIME to listOf(5), MANGA to emptyList(), CHARACTER to listOf(1), STUDIO to listOf(1))
        // Nobody waits for them, not even when a person started the Sync.
        assertEquals(SyncOutcome.Done, step.run(background.copy(startedByPerson = true, full = true)))

        assertEquals(asked(AllKinds - STAFF), remote.calls.last())
        assertEquals(
            mapOf(ANIME to listOf(5), CHARACTER to listOf(1), STAFF to listOf(3), STUDIO to listOf(1)),
            storedIds(),
        )
    }

    @Test
    fun laterPagesComeOneKindPerRequest() = runFavouritesTest {
        answer(
            ANIME to listOf(1),
            MANGA to listOf(1),
            CHARACTER to listOf(1),
            STAFF to listOf(1),
            STUDIO to emptyList(),
            more = setOf(ANIME, STAFF),
        )
        answer(ANIME to listOf(2), more = setOf(ANIME))
        answer(ANIME to listOf(3))
        answer(STAFF to listOf(2))

        assertEquals(SyncOutcome.Done, step.run(background))

        assertEquals(
            listOf(
                asked(AllKinds),
                asked(setOf(ANIME), page = 2),
                asked(setOf(ANIME), page = 3),
                asked(setOf(STAFF), page = 2),
            ),
            remote.calls,
        )
        assertEquals(listOf(1, 2, 3), storedIds()[ANIME])
        assertEquals(listOf(1, 2), storedIds()[STAFF])
        assertEquals(AllKinds, fetchedAt().keys)
    }

    @Test
    fun theOrderIsAniListsNumberAndItsAnswerWhereTwoShareOne() = runFavouritesTest {
        val orders = listOf(1 to 17, 2 to null, 3 to 17, 4 to 2)
        val page = FetchedFavourites(orders.map { (id, order) -> FetchedFavourite(favourite(ANIME, id), order) }, true)
        remote.enqueueFavourites(
            Result.success(
                favouritesOf(MANGA to emptyList()).let {
                    it.copy(
                        pages =
                        it.pages + (ANIME to page),
                    )
                },
            ),
        )
        // The one on both pages moved down meanwhile.
        val next =
            FetchedFavourites(
                listOf(FetchedFavourite(favourite(ANIME, 4), 30), FetchedFavourite(favourite(ANIME, 5), 0)),
                false,
            )
        remote.enqueueFavourites(Result.success(ViewerFavourites(testViewer.id, mapOf(ANIME to next))))

        step.run(background)

        assertEquals(listOf(5, 4, 1, 3, 2), storedIds()[ANIME])
    }

    @Test
    fun theCardsGoToTheCatalogue() = runFavouritesTest {
        fetchAll()

        assertEquals(
            (favourite(ANIME, 1) as Favourite.Media).card.title.romaji,
            database.catalogueDao().media(id = 1, showAdult = false).first()?.titleRomaji,
        )
        assertEquals("STUDIO 2", database.catalogueDao().person(PersonKind.STUDIO, 2).first()?.nameFull)
    }

    @Test
    fun aFailureKeepsWhatIsWholeAndTheOldListOfTheRest() = runFavouritesTest {
        fetchAll()
        scope.advanceTimeBy(7.days)
        answer(
            ANIME to listOf(8),
            MANGA to listOf(8),
            CHARACTER to listOf(8),
            STAFF to listOf(8),
            STUDIO to listOf(8),
            more = setOf(ANIME),
        )
        remote.enqueueFavourites(Result.failure(AppError.Network()))

        assertEquals(TemporaryFailure(Reason.Offline), step.run(background))

        assertEquals(listOf(1, 2), storedIds()[ANIME])
        assertEquals(listOf(8), storedIds()[STUDIO])
        assertEquals(TestStart, fetchedAt()[ANIME])

        // Only what is missing is asked for by the next one.
        answer(ANIME to listOf(8))
        assertEquals(SyncOutcome.Done, step.run(background))
        assertEquals(asked(setOf(ANIME)), remote.calls.last())
    }

    @Test
    fun aRefusedTokenEndsTheSync() = runFavouritesTest {
        remote.enqueueFavourites(Result.failure(RefusedToken))

        assertEquals(SyncOutcome.TokenRefused, step.run(background))
    }

    @Test
    fun aKindThatAniListLeavesOutIsNotTakenForAnEmptyOne() = runFavouritesTest {
        answer(ANIME to listOf(1))

        assertIs<SyncOutcome.Rejected>(step.run(background))

        assertEquals(setOf(ANIME), fetchedAt().keys)
    }

    @Test
    fun nothingIsStoredOfSomeoneElseOrAfterALogout() = runFavouritesTest {
        remote.enqueueFavourites(Result.success(favouritesOf(ANIME to listOf(1), viewerId = 8)))
        assertIs<SyncOutcome.Rejected>(step.run(background))

        database.sessionDataDao().wipe()
        answer(ANIME to listOf(1), more = setOf(ANIME))
        assertIs<SyncOutcome.Rejected>(step.run(background))

        assertEquals(emptyMap(), storedIds())
        assertEquals(2, remote.calls.size)
    }

    @Test
    fun aSyncThatWaitedForItsPagesDoesNotUndoALaterRefresh() = runFavouritesTest {
        fetchAll()
        scope.advanceTimeBy(7.days)
        answer(
            ANIME to listOf(1),
            MANGA to listOf(1),
            CHARACTER to listOf(1),
            STAFF to listOf(1),
            STUDIO to listOf(1),
            more = setOf(ANIME),
        )
        val lastPage = remote.enqueueLateFavourites()
        val sync = scope.async { step.run(background) }
        scope.advanceTimeBy(1.hours)
        answer(ANIME to listOf(9))
        repository.favourites(ANIME, refresh = true).first { it is Cached.Content && !it.refreshing }

        lastPage.complete(Result.success(favouritesOf(ANIME to listOf(2))))

        assertEquals(SyncOutcome.Done, sync.await())
        assertEquals(listOf(9), storedIds()[ANIME])
        assertEquals(TestStart + 7.days + 1.hours, fetchedAt()[ANIME])
    }

    @Test
    fun aListStoredWhileTheClockWasAheadIsReplaced() = runFavouritesTest {
        fetchAll()
        database.favouriteWriteDao().replace(ANIME, listOf(1), fetchedAt = TestStart + 365.days)
        answer(ANIME to listOf(2))

        assertEquals(SyncOutcome.Done, step.run(background))

        assertEquals(listOf(2), storedIds()[ANIME])
        assertEquals(TestStart, fetchedAt()[ANIME])
    }

    private suspend fun FavouritesTest.fetchedAt() =
        database.favouriteDao().syncs().associate { it.kind to it.fetchedAt }
}
