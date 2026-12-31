// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.profile.data

import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.common.Lane
import dev.vlamikx.anikanso.core.model.FavouriteKind
import dev.vlamikx.anikanso.core.model.FavouriteKind.ANIME
import dev.vlamikx.anikanso.core.model.FavouriteKind.CHARACTER
import dev.vlamikx.anikanso.core.model.FavouriteKind.STUDIO
import dev.vlamikx.anikanso.core.testing.FakeConnectivity
import dev.vlamikx.anikanso.core.testing.TestStart
import dev.vlamikx.anikanso.feature.profile.api.Heart
import dev.vlamikx.anikanso.feature.profile.data.ScriptedProfileRemoteDataSource.Call
import dev.vlamikx.anikanso.feature.profile.data.ScriptedProfileRemoteDataSource.Companion.RefusedToken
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

/** The heart on real Room, with AniList's answers scripted. */
@OptIn(ExperimentalCoroutinesApi::class) // Moving the virtual time.
class FavouritesImplTest {

    private val done = Result.success(Unit)

    @Test
    fun theHeartFlipsAtOnceAndTheAnswerRewritesItsKind() = runFavouritesTest {
        fetchAll()
        scope.advanceTimeBy(1.hours)
        val answer = remote.enqueueLateToggle()

        val toggle = scope.async { favourites.toggle(CHARACTER, 3) }
        scope.runCurrent()

        // A new one is the last.
        assertEquals(listOf(1, 2, 3), stored(CHARACTER))
        assertEquals(Heart(isFavourite = true, canToggle = true), favourites.heart(CHARACTER, 3).first())

        // Someone sorted them elsewhere, and added one.
        answer.complete(page(CHARACTER, 2, 1, 4, 3))

        assertEquals(done, toggle.await())
        assertEquals(listOf(2, 1, 4, 3), stored(CHARACTER))
        assertEquals(TestStart + 1.hours, database.favouriteDao().fetchedAt(CHARACTER).first())
        assertEquals(listOf<Call>(toggled(CHARACTER, 3)), remote.calls.drop(1))
        // The others are as they were, though they have the same ids.
        assertEquals(listOf(1, 2), stored(STUDIO))
        assertEquals(TestStart, database.favouriteDao().fetchedAt(STUDIO).first())
    }

    @Test
    fun aFavouriteIsTakenOut() = runFavouritesTest {
        fetchAll()
        remote.enqueueToggle(page(STUDIO, 2))

        assertEquals(done, favourites.toggle(STUDIO, 1))

        assertEquals(listOf(2), stored(STUDIO))
        assertEquals(Heart(isFavourite = false, canToggle = true), favourites.heart(STUDIO, 1).first())
    }

    @Test
    fun aFailurePutsItBackInItsPlace() = runFavouritesTest {
        fetchAll()
        for (failure in listOf(AppError.NotAnswering(), RefusedToken)) {
            for (id in listOf(1, 3)) {
                val answer = remote.enqueueLateToggle()
                val toggle = scope.async { favourites.toggle(CHARACTER, id) }
                scope.runCurrent()
                assertEquals(if (id == 1) listOf(2) else listOf(1, 2, 3), stored(CHARACTER))

                answer.complete(Result.failure(failure))

                assertEquals(failure, toggle.await().exceptionOrNull())
                assertEquals(listOf(1, 2), stored(CHARACTER))
            }
        }
    }

    /** The stored ones were old: it was a Favourite already, so the first toggle took it out. */
    @Test
    fun anAnswerThatSaysTheOppositeIsToggledOnceMore() = runFavouritesTest {
        fetchAll()
        remote.enqueueToggle(page(CHARACTER, 1, 2))
        val second = remote.enqueueLateToggle()

        val toggle = scope.async { favourites.toggle(CHARACTER, 3) }
        scope.runCurrent()
        assertEquals(listOf(1, 2, 3), stored(CHARACTER))
        second.complete(page(CHARACTER, 1, 2, 3))

        assertEquals(done, toggle.await())
        assertEquals(listOf(1, 2, 3), stored(CHARACTER))
        assertEquals(List(2) { toggled(CHARACTER, 3) }, remote.calls.drop(1))
    }

    @Test
    fun anAnswerThatStaysTheOppositeIsAFailure() = runFavouritesTest {
        fetchAll()
        repeat(2) { remote.enqueueToggle(page(CHARACTER, 1, 2)) }

        assertIs<AppError.Unknown>(favourites.toggle(CHARACTER, 3).exceptionOrNull())

        assertEquals(listOf(1, 2), stored(CHARACTER))
        assertEquals(3, remote.calls.size)
    }

    @Test
    fun moreThanOnePageIsFetchedBeforeTheAnswerIsTrusted() = runFavouritesTest {
        fetchAll()
        remote.enqueueToggle(page(CHARACTER, 1, 2, more = true))
        answer(CHARACTER to listOf(4), more = setOf(CHARACTER))
        answer(CHARACTER to listOf(3))

        assertEquals(done, favourites.toggle(CHARACTER, 3))

        assertEquals(listOf(1, 2, 4, 3), stored(CHARACTER))
        assertEquals(
            listOf(
                toggled(CHARACTER, 3),
                asked(setOf(CHARACTER), page = 2, lane = Lane.Now),
                asked(setOf(CHARACTER), page = 3, lane = Lane.Now),
            ),
            remote.calls.drop(1),
        )
    }

    /** AniList took it. A failure would put the heart back. */
    @Test
    fun aLaterPageThatFailsLeavesTheHeartFlipped() = runFavouritesTest {
        fetchAll()
        remote.enqueueToggle(page(CHARACTER, 1, 2, more = true))
        remote.enqueueFavourites(Result.failure(AppError.Network()))

        assertEquals(done, favourites.toggle(CHARACTER, 3))

        assertEquals(listOf(1, 2, 3), stored(CHARACTER))
    }

    @Test
    fun aSecondTapDuringTheRequestTakesItBackOnAniListToo() = runFavouritesTest {
        fetchAll()
        val answer = remote.enqueueLateToggle()
        remote.enqueueToggle(page(CHARACTER, 1, 2))

        val toggles = List(2) { scope.async { favourites.toggle(CHARACTER, 3) }.also { scope.runCurrent() } }
        assertEquals(listOf(1, 2), stored(CHARACTER))
        answer.complete(page(CHARACTER, 1, 2, 3))

        assertEquals(List(2) { done }, toggles.map { it.await() })
        assertEquals(listOf(1, 2), stored(CHARACTER))
        assertEquals(List(2) { toggled(CHARACTER, 3) }, remote.calls.drop(1))
    }

    @Test
    fun aFailureOfWhatWasTakenBackIsNone() = runFavouritesTest {
        fetchAll()
        val answer = remote.enqueueLateToggle()

        val toggles = List(2) { scope.async { favourites.toggle(CHARACTER, 3) }.also { scope.runCurrent() } }
        answer.complete(Result.failure(AppError.Network()))

        assertEquals(List(2) { done }, toggles.map { it.await() })
        assertEquals(listOf(1, 2), stored(CHARACTER))
        assertEquals(2, remote.calls.size)
    }

    /** AniList gave this list before it had the tap. */
    @Test
    fun aSyncDuringTheRequestKeepsTheHeart() = runFavouritesTest {
        val answer = remote.enqueueLateToggle()
        val toggle = scope.async { favourites.toggle(CHARACTER, 3) }
        scope.runCurrent()

        fetchAll()
        assertEquals(listOf(1, 2, 3), stored(CHARACTER))

        answer.complete(Result.failure(AppError.Network()))
        toggle.await()
        assertEquals(listOf(1, 2), stored(CHARACTER))
    }

    @Test
    fun aSyncThatBeganBeforeTheAnswerDoesNotPutTheHeartBack() = runFavouritesTest {
        fetchAll()
        val old = remote.enqueueLateFavourites()
        val sync = scope.launch { step.run(firstSync) }
        scope.advanceTimeBy(1.hours)
        remote.enqueueToggle(page(CHARACTER, 1, 2, 3))
        favourites.toggle(CHARACTER, 3)

        old.complete(Result.success(favouritesOf(*AllKinds.map { it to listOf(1, 2) }.toTypedArray())))
        sync.join()

        assertEquals(listOf(1, 2, 3), stored(CHARACTER))
    }

    /** The last tap is the one that says so: those before it no longer offer to try again. */
    @Test
    fun aFailureAfterThreeTapsIsThatOfTheLastOneToo() = runFavouritesTest {
        fetchAll()
        val answer = remote.enqueueLateToggle()

        val toggles = List(3) { scope.async { favourites.toggle(CHARACTER, 3) }.also { scope.runCurrent() } }
        assertEquals(listOf(1, 2, 3), stored(CHARACTER))
        answer.complete(Result.failure(AppError.Network()))

        assertIs<AppError.Network>(toggles.map { it.await() }.last().exceptionOrNull())
        assertEquals(listOf(1, 2), stored(CHARACTER))
        assertEquals(2, remote.calls.size)
    }

    @Test
    fun aTapDuringTheSecondRequestIsSentAsWell() = runFavouritesTest {
        fetchAll()
        val answers = List(2) { remote.enqueueLateToggle() }
        remote.enqueueToggle(page(CHARACTER, 1, 2, 3))

        val first = List(2) { scope.async { favourites.toggle(CHARACTER, 3) }.also { scope.runCurrent() } }
        answers[0].complete(page(CHARACTER, 1, 2, 3))
        scope.runCurrent()
        val last = scope.async { favourites.toggle(CHARACTER, 3) }
        scope.runCurrent()
        answers[1].complete(page(CHARACTER, 1, 2))

        assertEquals(List(3) { done }, (first + last).map { it.await() })
        assertEquals(listOf(1, 2, 3), stored(CHARACTER))
        assertEquals(4, remote.calls.size)
    }

    @Test
    fun twoThatFailGoBackInTheirOldOrder() = runFavouritesTest {
        fetchAll()
        repeat(2) { remote.enqueueToggle(Result.failure(AppError.Network())) }

        val toggles = listOf(1, 2).map { scope.async { favourites.toggle(CHARACTER, it) } }
        toggles.forEach { it.await() }

        assertEquals(listOf(1, 2), stored(CHARACTER))
    }

    /** The stored ones were old, and a Sync found that out before AniList refused. */
    @Test
    fun aFailureGoesBackToWhatASyncFoundMeanwhile() = runFavouritesTest {
        fetchAll()
        val answer = remote.enqueueLateToggle()
        val toggle = scope.async { favourites.toggle(CHARACTER, 2) }
        scope.advanceTimeBy(1.hours)
        assertEquals(listOf(1), stored(CHARACTER))

        remote.enqueueFavourites(Result.success(favouritesOf(*AllKinds.map { it to listOf(3, 2) }.toTypedArray())))
        step.run(firstSync)
        assertEquals(listOf(3), stored(CHARACTER))
        answer.complete(Result.failure(AppError.Network()))

        toggle.await()
        assertEquals(listOf(3, 2), stored(CHARACTER))
    }

    @Test
    fun aFirstPageThatSaysTheOppositeCountsThoughALaterOneFails() = runFavouritesTest {
        fetchAll()
        remote.enqueueToggle(page(CHARACTER, 1, 2, more = true))
        remote.enqueueFavourites(Result.failure(AppError.Network()))
        remote.enqueueToggle(page(CHARACTER, 1))

        assertEquals(done, favourites.toggle(CHARACTER, 2))

        assertEquals(listOf(1), stored(CHARACTER))
        assertEquals(List(2) { toggled(CHARACTER, 2) }, remote.calls.filterIsInstance<Call.Toggle>())
    }

    @Test
    fun aToggleIsFinishedWithoutItsCaller() = runFavouritesTest {
        fetchAll()
        val answer = remote.enqueueLateToggle()
        val page = scope.launch { favourites.toggle(CHARACTER, 3) }
        scope.runCurrent()

        page.cancel()
        answer.complete(page(CHARACTER, 3))
        scope.runCurrent()

        assertEquals(listOf(3), stored(CHARACTER))
    }

    @Test
    fun aLogoutEndsItAndNothingIsStoredAfterwards() = runFavouritesTest {
        fetchAll()
        val answer = remote.enqueueLateToggle()
        scope.launch { favourites.toggle(CHARACTER, 3) }
        scope.runCurrent()

        favourites.cancelRunning()
        database.sessionDataDao().wipe()
        answer.complete(page(CHARACTER, 3))
        scope.runCurrent()

        assertEquals(emptyList(), stored(CHARACTER))
        assertEquals(null, favourites.heart(CHARACTER, 3).first())
        assertIs<AppError.Unauthorized>(favourites.toggle(CHARACTER, 3).exceptionOrNull())
        assertEquals(2, remote.calls.size)
    }

    @Test
    fun offlineTheHeartCannotBeTapped() {
        val offline = FakeConnectivity().apply { online.value = false }
        runFavouritesTest(offline) {
            assertEquals(Heart(isFavourite = false, canToggle = false), favourites.heart(ANIME, 1).first())
        }
    }

    private suspend fun FavouritesTest.stored(kind: FavouriteKind) = database.favouriteDao().ids(kind)

    private fun toggled(kind: FavouriteKind, id: Int): Call = Call.Toggle(kind, id, Lane.Now)

    private fun page(kind: FavouriteKind, vararg ids: Int, more: Boolean = false) = Result.success(
        FetchedFavourites(ids.map { FetchedFavourite(favourite(kind, it), order = 1) }, hasNextPage = more),
    )
}
