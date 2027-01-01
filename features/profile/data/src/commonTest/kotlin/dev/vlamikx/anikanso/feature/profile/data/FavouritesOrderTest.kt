// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.profile.data

import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.common.Lane
import dev.vlamikx.anikanso.core.model.FavouriteKind
import dev.vlamikx.anikanso.core.model.FavouriteKind.ANIME
import dev.vlamikx.anikanso.core.model.FavouriteKind.CHARACTER
import dev.vlamikx.anikanso.core.model.FavouriteKind.STUDIO
import dev.vlamikx.anikanso.core.testing.TestStart
import dev.vlamikx.anikanso.feature.profile.data.ScriptedProfileRemoteDataSource.Call
import dev.vlamikx.anikanso.feature.profile.data.ScriptedProfileRemoteDataSource.Companion.RefusedToken
import dev.vlamikx.anikanso.feature.profile.domain.Favourite
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.time.Duration.Companion.hours

/** Putting the Favourites in order, on real Room with AniList's answers scripted. */
@OptIn(ExperimentalCoroutinesApi::class) // Moving the virtual time.
class FavouritesOrderTest {

    private val done = Result.success(Unit)

    @Test
    fun aNewOrderIsStoredAtOnceAndSentWholeInTheNowLane() = runFavouritesTest {
        fetch(CHARACTER, 1, 2, 3)
        fetch(STUDIO, 1, 2, 3)
        val answer = remote.enqueueLateReorder()

        val saving = scope.async { repository.reorder(CHARACTER, listOf(3, 1, 2)) }
        scope.runCurrent()
        assertEquals(listOf(3, 1, 2), stored(CHARACTER))
        answer.complete(done)

        assertEquals(done, saving.await())
        assertEquals(listOf(3, 1, 2), stored(CHARACTER))
        // The others are as they were, though they have the same ids.
        assertEquals(listOf(1, 2, 3), stored(STUDIO))
        assertEquals(listOf<Call>(Call.Reorder(CHARACTER, listOf(3, 1, 2), Lane.Now)), remote.calls.drop(2))
    }

    @Test
    fun aFailurePutsTheOldOrderBack() = runFavouritesTest {
        fetch(CHARACTER, 1, 2, 3)
        for (failure in listOf(AppError.NotAnswering(), RefusedToken)) {
            remote.enqueueReorder(Result.failure(failure))

            assertEquals(failure, repository.reorder(CHARACTER, listOf(3, 1, 2)).exceptionOrNull())

            assertEquals(listOf(1, 2, 3), stored(CHARACTER))
        }
    }

    /** Whoever turned adult content off doesn't see them, but AniList gets the whole kind. */
    @Test
    fun hiddenAdultTitlesStayInTheirPlaces() = runFavouritesTest {
        val page = listOf(1, 2, 3, 4).map {
            FetchedFavourite(Favourite.Media(mediaCard(it, isAdult = it == 2)), order = it)
        }
        remote.enqueueFavourites(
            Result.success(ViewerFavourites(testViewer.id, mapOf(ANIME to FetchedFavourites(page, false)))),
        )
        repository.fetchAll(ANIME).getOrThrow()
        assertEquals(listOf(1, 3, 4), repository.stored(ANIME).first()?.ids)
        remote.enqueueReorder(done)

        repository.reorder(ANIME, listOf(4, 1, 3)).getOrThrow()

        assertEquals(listOf(4, 2, 1, 3), stored(ANIME))
        assertEquals(Call.Reorder(ANIME, listOf(4, 2, 1, 3), Lane.Now), remote.calls.last())
    }

    @Test
    fun allPagesAreFetchedAgainBeforeTheyArePutInOrder() = runFavouritesTest {
        fetchAll()
        answer(CHARACTER to listOf(1, 2), more = setOf(CHARACTER))
        answer(CHARACTER to listOf(3))

        assertEquals(done, repository.fetchAll(CHARACTER))

        assertEquals(listOf(1, 2, 3), stored(CHARACTER))
        assertEquals(
            listOf(1, 2).map { asked(setOf(CHARACTER), page = it, lane = Lane.Now) },
            remote.calls.drop(1),
        )
    }

    @Test
    fun theNextEditWaitsForTheLastOrderToBeSaved() = runFavouritesTest {
        fetch(CHARACTER, 1, 2)
        val answer = remote.enqueueLateReorder()
        scope.launch { repository.reorder(CHARACTER, listOf(2, 1)) }
        scope.runCurrent()

        answer(CHARACTER to listOf(2, 1))
        val fetching = scope.async { repository.fetchAll(CHARACTER) }
        scope.runCurrent()
        assertEquals(2, remote.calls.size)
        answer.complete(done)

        assertEquals(done, fetching.await())
        assertEquals(3, remote.calls.size)
        assertEquals(listOf(2, 1), stored(CHARACTER))
    }

    /** AniList gave this list before it had the new order. */
    @Test
    fun aFetchThatBeganBeforeDoesNotBringTheOldOrderBack() = runFavouritesTest {
        fetchAll()
        val old = remote.enqueueLateFavourites()
        val sync = scope.launch { step.run(firstSync) }
        scope.advanceTimeBy(1.hours)
        remote.enqueueReorder(done)
        repository.reorder(CHARACTER, listOf(2, 1)).getOrThrow()
        assertEquals(TestStart + 1.hours, database.favouriteDao().fetchedAt(CHARACTER).first())

        old.complete(Result.success(favouritesOf(*AllKinds.map { it to listOf(1, 2) }.toTypedArray())))
        sync.join()

        assertEquals(listOf(2, 1), stored(CHARACTER))
    }

    @Test
    fun aFetchDuringTheRequestIsPutInOrderToo() = runFavouritesTest {
        fetchAll()
        val answer = remote.enqueueLateReorder()
        val saving = scope.async { repository.reorder(CHARACTER, listOf(2, 1)) }
        scope.runCurrent()
        // One was added elsewhere.
        answer(*AllKinds.map { it to listOf(1, 2, 3) }.toTypedArray())
        step.run(firstSync)
        assertEquals(listOf(1, 2, 3), stored(CHARACTER))

        answer.complete(done)

        assertEquals(done, saving.await())
        assertEquals(listOf(2, 1, 3), stored(CHARACTER))
    }

    @Test
    fun aFailureKeepsTheOrderThatAFetchBroughtMeanwhile() = runFavouritesTest {
        fetch(CHARACTER, 1, 2, 3)
        val answer = remote.enqueueLateReorder()
        val saving = scope.async { repository.reorder(CHARACTER, listOf(3, 2, 1)) }
        scope.runCurrent()
        scope.advanceTimeBy(1.hours)
        answer(*AllKinds.map { it to listOf(2, 1, 3) }.toTypedArray())
        step.run(firstSync)

        answer.complete(Result.failure(AppError.Network()))

        assertIs<AppError.Network>(saving.await().exceptionOrNull())
        assertEquals(listOf(2, 1, 3), stored(CHARACTER))
    }

    /** The heart was tapped first, and its answer still has the old order. */
    @Test
    fun anOrderWaitsForAHeartAndIsKeptWhenThatIsAnswered() = runFavouritesTest {
        fetch(CHARACTER, 1, 2)
        val toggled = remote.enqueueLateToggle()
        val heart = scope.async { favourites.toggle(CHARACTER, 3) }
        scope.runCurrent()
        remote.enqueueReorder(done)
        val saving = scope.async { repository.reorder(CHARACTER, listOf(3, 2, 1)) }
        scope.runCurrent()
        assertEquals(listOf(3, 2, 1), stored(CHARACTER))
        assertEquals(2, remote.calls.size)

        toggled.complete(
            Result.success(
                FetchedFavourites(listOf(1, 2, 3).map { FetchedFavourite(favourite(CHARACTER, it), it) }, false),
            ),
        )

        assertEquals(listOf(done, done), listOf(heart.await(), saving.await()))
        assertEquals(listOf(3, 2, 1), stored(CHARACTER))
        assertEquals(Call.Reorder(CHARACTER, listOf(3, 2, 1), Lane.Now), remote.calls.last())
    }

    @Test
    fun aHeartThatFailsKeepsTheNewOrder() = runFavouritesTest {
        fetch(CHARACTER, 1, 2)
        val toggled = remote.enqueueLateToggle()
        val heart = scope.async { favourites.toggle(CHARACTER, 3) }
        scope.runCurrent()
        remote.enqueueReorder(done)
        val saving = scope.async { repository.reorder(CHARACTER, listOf(2, 1)) }
        scope.runCurrent()

        toggled.complete(Result.failure(AppError.Network()))

        assertIs<AppError.Network>(heart.await().exceptionOrNull())
        assertEquals(done, saving.await())
        assertEquals(listOf(2, 1), stored(CHARACTER))
        assertEquals(Call.Reorder(CHARACTER, listOf(2, 1), Lane.Now), remote.calls.last())
    }

    @Test
    fun anOrderIsSavedWithoutItsCaller() = runFavouritesTest {
        fetch(CHARACTER, 1, 2)
        val answer = remote.enqueueLateReorder()
        val page = scope.launch { repository.reorder(CHARACTER, listOf(2, 1)) }
        scope.runCurrent()

        page.cancel()
        answer.complete(Result.failure(AppError.Network()))
        scope.runCurrent()

        assertEquals(listOf(1, 2), stored(CHARACTER))
    }

    @Test
    fun aLogoutEndsItAndNothingIsStoredAfterwards() = runFavouritesTest {
        fetch(CHARACTER, 1, 2)
        val answer = remote.enqueueLateReorder()
        scope.launch { repository.reorder(CHARACTER, listOf(2, 1)) }
        scope.runCurrent()

        changes.cancelRunning()
        database.sessionDataDao().wipe()
        answer.complete(Result.failure(AppError.Network()))
        scope.runCurrent()

        assertEquals(emptyList(), stored(CHARACTER))
        assertIs<AppError.Unauthorized>(repository.reorder(CHARACTER, listOf(2, 1)).exceptionOrNull())
        assertIs<AppError.Unauthorized>(repository.fetchAll(CHARACTER).exceptionOrNull())
        assertEquals(2, remote.calls.size)
    }

    private suspend fun FavouritesTest.fetch(kind: FavouriteKind, vararg ids: Int) {
        answer(kind to ids.toList())
        repository.fetchAll(kind).getOrThrow()
    }

    private suspend fun FavouritesTest.stored(kind: FavouriteKind) = database.favouriteDao().ids(kind)
}
