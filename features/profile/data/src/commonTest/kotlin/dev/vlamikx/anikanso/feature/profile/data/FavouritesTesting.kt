// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.profile.data

import dev.vlamikx.anikanso.core.common.Lane
import dev.vlamikx.anikanso.core.common.SyncContext
import dev.vlamikx.anikanso.core.database.AppDatabase
import dev.vlamikx.anikanso.core.database.inMemoryAppDatabase
import dev.vlamikx.anikanso.core.model.FavouriteKind
import dev.vlamikx.anikanso.core.model.MediaCard
import dev.vlamikx.anikanso.core.model.MediaCover
import dev.vlamikx.anikanso.core.model.MediaTitle
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.PersonCard
import dev.vlamikx.anikanso.core.model.PersonKind
import dev.vlamikx.anikanso.core.model.PersonName
import dev.vlamikx.anikanso.core.testing.FakeConnectivity
import dev.vlamikx.anikanso.core.testing.TestDispatcherProvider
import dev.vlamikx.anikanso.core.testing.testClock
import dev.vlamikx.anikanso.feature.profile.data.ScriptedProfileRemoteDataSource.Call
import dev.vlamikx.anikanso.feature.profile.domain.Favourite
import dev.vlamikx.anikanso.feature.profile.domain.FavouritesPage
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestResult
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.assertEquals

/** The Favourites on a real database that has the Viewer 7, with AniList's answers scripted. */
internal class FavouritesTest(
    val scope: TestScope,
    val database: AppDatabase,
    val remote: ScriptedProfileRemoteDataSource,
    val step: FavouritesSyncStep,
    val repository: FavouritesRepositoryImpl,
    val favourites: FavouritesImpl,
    val changes: FavouriteChanges,
) {
    /** AniList answers the next request with these ids of each kind, in this order. */
    fun answer(vararg ids: Pair<FavouriteKind, List<Int>>, more: Set<FavouriteKind> = emptySet()) =
        remote.enqueueFavourites(Result.success(favouritesOf(*ids, more = more)))

    /** What is stored of every kind. */
    suspend fun storedIds(): Map<FavouriteKind, List<Int>> = FavouriteKind.entries.associateWith {
        repository.stored(it).first()?.ids.orEmpty()
    }.filterValues { it.isNotEmpty() }

    /** Runs the first Sync after a login, which finds the ids 1 and 2 of every kind. */
    suspend fun fetchAll() {
        answer(*FavouriteKind.entries.map { it to listOf(1, 2) }.toTypedArray())
        step.run(firstSync)
        assertEquals(asked(AllKinds), remote.calls.last())
    }
}

internal fun runFavouritesTest(
    connectivity: FakeConnectivity = FakeConnectivity(),
    test: suspend FavouritesTest.() -> Unit,
): TestResult = runTest {
    val clock = testClock()
    val dispatchers = TestDispatcherProvider(StandardTestDispatcher(testScheduler))
    val database = inMemoryAppDatabase(dispatchers)
    val remote = ScriptedProfileRemoteDataSource(clock)
    val tapped = TappedHearts()
    val fetch = FavouritesFetch(remote, tapped, database, clock)
    val changes = FavouriteChanges(tapped, dispatchers)
    val order = FavouritesOrder(remote, changes, tapped, database, clock)
    try {
        database.viewerWriteDao().replace(testViewer)
        FavouritesTest(
            scope = this,
            database = database,
            remote = remote,
            step = FavouritesSyncStep(fetch, database, clock),
            repository = FavouritesRepositoryImpl(fetch, changes, order, database, clock, dispatchers),
            favourites = FavouritesImpl(remote, fetch, tapped, changes, database, connectivity, dispatchers),
            changes = changes,
        ).test()
    } finally {
        database.close()
    }
}

/** A Sync that the app started by itself. */
internal val background = SyncContext(viewerId = 7, startedByPerson = false, firstAfterLogin = false, full = false)

internal val firstSync = background.copy(firstAfterLogin = true, full = true)

internal val AllKinds = FavouriteKind.entries.toSet()

/** The Sync asked for this page. */
internal fun asked(kinds: Set<FavouriteKind>, page: Int = 1, lane: Lane = Lane.Later): Call =
    Call.Favourites(kinds, page, lane)

/** One page with these ids of each kind, in this order. There are more of the kinds in [more]. */
internal fun favouritesOf(
    vararg ids: Pair<FavouriteKind, List<Int>>,
    more: Set<FavouriteKind> = emptySet(),
    viewerId: Int = testViewer.id,
) = ViewerFavourites(
    viewerId = viewerId,
    pages = ids.associate { (kind, some) ->
        kind to FetchedFavourites(some.map { FetchedFavourite(favourite(kind, it), order = 1) }, kind in more)
    },
)

internal val FavouritesPage.ids: List<Int>
    get() = items.map { it.id }

internal fun favourite(kind: FavouriteKind, id: Int): Favourite = when (kind) {
    FavouriteKind.ANIME -> Favourite.Media(mediaCard(id, MediaType.ANIME))

    // AniList gives each media an id of its own, whichever its type.
    FavouriteKind.MANGA -> Favourite.Media(mediaCard(id + MANGA_IDS, MediaType.MANGA))

    FavouriteKind.CHARACTER -> person(PersonKind.CHARACTER, id)

    FavouriteKind.STAFF -> person(PersonKind.STAFF, id)

    FavouriteKind.STUDIO -> person(PersonKind.STUDIO, id)
}

internal const val MANGA_IDS = 1_000

private fun person(kind: PersonKind, id: Int) = Favourite.Person(PersonCard(kind, id, PersonName(full = "$kind $id")))

internal fun mediaCard(id: Int, type: MediaType = MediaType.ANIME, isAdult: Boolean = false) = MediaCard(
    id = id,
    type = type,
    format = null,
    status = null,
    isAdult = isAdult,
    title = MediaTitle(romaji = "Title $id", english = null, native = null),
    cover = MediaCover(medium = null, large = null, extraLarge = null, color = null),
    episodes = null,
    chapters = null,
    volumes = null,
    startYear = null,
    weightedScore = null,
    genres = emptyList(),
    nextAiringEpisode = null,
)
