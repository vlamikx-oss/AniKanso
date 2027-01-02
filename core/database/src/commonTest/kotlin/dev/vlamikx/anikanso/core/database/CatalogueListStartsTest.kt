// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.database

import androidx.room3.executeSQL
import androidx.room3.useWriterConnection
import app.cash.turbine.test
import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.common.Cached
import dev.vlamikx.anikanso.core.model.MediaCard
import dev.vlamikx.anikanso.core.model.MediaCover
import dev.vlamikx.anikanso.core.model.MediaTitle
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.PersonCard
import dev.vlamikx.anikanso.core.model.PersonKind
import dev.vlamikx.anikanso.core.model.PersonName
import dev.vlamikx.anikanso.core.testing.TestDispatcherProvider
import dev.vlamikx.anikanso.core.testing.TestStart
import dev.vlamikx.anikanso.core.testing.UnevenDispatcher
import dev.vlamikx.anikanso.core.testing.testClock
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestResult
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds

@OptIn(ExperimentalCoroutinesApi::class) // Moving the virtual time.
class CatalogueListStartsTest {

    @Test
    fun oneFetchFillsEveryListAndEachGivesItsStart() = runStartsTest {
        assertEquals(mapOf("media" to listOf(1, 2), "people" to listOf(7, 7), "none" to emptyList()), open(count = 2))

        assertEquals(1, fetches)
        // The rest of the page is there for whoever opens the whole list.
        assertEquals(4, database.pagedListDao().nextPosition("media"))
        assertEquals(RemoteKeyEntity("media", nextPage = 2, TestStart, TestStart), key("media"))
        assertEquals(RemoteKeyEntity("none", nextPage = null, TestStart, TestStart), key("none"))
    }

    @Test
    fun theEdgesStayWithTheirPlaces() = runStartsTest {
        open()

        val people = starts().items(count = 15, showAdult = false) { error("Nothing is due.") }.first()
        assertEquals(listOf("a", "b"), (people as Cached.Content).value.lists["people"]?.items?.map { it.edge })
    }

    @Test
    fun aHiddenAdultMediaLeavesItsPlaceToTheNext() = runStartsTest {
        pages = pages + ("media" to CataloguePage(listOf(media(1, isAdult = true), media(2)), hasNextPage = false))

        assertEquals(listOf(2), open(count = 1)["media"])
    }

    @Test
    fun aListHasMoreThanItsStartWhenTheDeviceOrAniListHas() = runStartsTest {
        pages = mapOf(
            "media" to CataloguePage((1..3).map { media(it) }, hasNextPage = false),
            // What is hidden does not count, but AniList may have others.
            "people" to CataloguePage(listOf(media(4), media(5, isAdult = true)), hasNextPage = true),
            "none" to CataloguePage(listOf(media(6), media(7, isAdult = true)), hasNextPage = false),
        )
        open()

        suspend fun more(count: Int) = (
            starts().items(count, showAdult = false) { error("Nothing is due.") }.first() as Cached.Content
            ).value.lists.mapValues { it.value.hasMore }

        assertEquals(mapOf("media" to true, "people" to true, "none" to false), more(count = 2))
        assertEquals(mapOf("media" to false, "people" to true, "none" to false), more(count = 3))
    }

    @Test
    fun theyAreFetchedAgainOnceTheOldestIsPastItsTtl() = runStartsTest {
        open()
        scope.advanceTimeBy(TTL - 1.milliseconds)
        open()
        assertEquals(1, fetches)

        scope.advanceTimeBy(1.milliseconds)
        open()
        assertEquals(2, fetches)
    }

    @Test
    fun aMissingListIsFetchedWhileTheOthersShow() = runStartsTest {
        open()
        database.useWriterConnection { it.executeSQL("DELETE FROM remote_keys WHERE label = 'none'") }
        val failure = AppError.Network()
        val answer = CompletableDeferred<Result<FetchedStarts<StaffEdge>>>()

        starts().items(count = 15, showAdult = false) {
            fetches++
            answer.await()
        }.test {
            val waiting = awaitItem() as Cached.Content
            assertEquals(setOf("media", "people"), waiting.value.lists.keys)
            assertEquals(true, waiting.refreshing)

            answer.complete(Result.failure(failure))
            assertEquals(Cached.Content(waiting.value, refreshing = false, failure), awaitItem())

            // Something else that changes what shows doesn't take the reason away.
            database.catalogueDao().upsert(media = listOf(media(1).card.copy(episodes = 3)))
            val changed = awaitItem() as Cached.Content
            assertEquals(failure, changed.failure)
        }
        assertEquals(2, fetches)
    }

    @Test
    fun theSectionIsStoredWithTheListsAndGoesWithItsMedia() = runStartsTest {
        open()

        val stored = starts().items(count = 15, showAdult = false) { error("Nothing is due.") }.first()
        assertEquals(SECTION, (stored as Cached.Content).value.section)
        assertEquals(StoredSnapshot(SECTION, TestStart), section.value.first())

        database.useWriterConnection { it.executeSQL("DELETE FROM media WHERE id = $MEDIA") }
        assertNull(section.value.first())
    }

    @Test
    fun aMissingOrUnreadableSectionMakesAllOfItDue() = runStartsTest {
        for (sql in listOf("DELETE FROM media_section", "UPDATE media_section SET json = '[]'")) {
            open()
            val before = fetches
            database.useWriterConnection { it.executeSQL(sql) }

            val answer = CompletableDeferred<Result<FetchedStarts<StaffEdge>>>()

            starts().items(count = 15, showAdult = false) {
                fetches++
                answer.await()
            }.test {
                val waiting = awaitItem() as Cached.Content
                assertEquals(setOf("media", "people", "none"), waiting.value.lists.keys)
                assertNull(waiting.value.section)
                assertEquals(true, waiting.refreshing)

                answer.complete(Result.success(FetchedStarts(pages, SECTION)))
                var latest = waiting
                while (latest.refreshing || latest.value.section == null) latest = awaitItem() as Cached.Content
                assertEquals(SECTION, latest.value.section)
            }
            assertEquals(before + 1, fetches)
        }
    }

    @Test
    fun listsThatALoginClearsWhileTheyShowAreFetchedAgain() = runStartsTest {
        open()

        starts().items(count = 15, showAdult = false) {
            fetches++
            Result.success(FetchedStarts(pages, SECTION))
        }.test {
            assertEquals(LABELS.toSet(), (awaitItem() as Cached.Content).value.lists.keys)

            // The section stays, as it is the same for everyone.
            database.sessionDataDao().resetLists()

            var latest = awaitItem()
            while (latest !is Cached.Content || latest.refreshing || latest.value.lists.size < LABELS.size) {
                latest = awaitItem()
            }
        }
        assertEquals(2, fetches)
    }

    @Test
    fun theyAreStoredTogetherOrNotAtAll() = runStartsTest {
        // Storing the last list fails, when the others are written.
        val broken = object : AbstractList<CatalogueItem>() {
            override val size = 1
            override fun get(index: Int): CatalogueItem = error("No such item.")
        }
        val answer = Result.success(
            FetchedStarts(pages + ("none" to CataloguePage(broken, hasNextPage = false)), SECTION),
        )

        val shown = starts().items(count = 15, showAdult = false) { answer }.first { it != Cached.Loading }

        assertIs<Cached.Failed>(shown)
        assertEquals(listOf(null, null, null), LABELS.map { key(it) })
        assertEquals(0, database.pagedListDao().nextPosition("media"))
        assertNull(section.value.first())
    }

    /** Otherwise the stats of a title come in after its lists. They are stored at once, but read apart, in any order. */
    @Test
    fun theListsNeverShowBeforeTheSection() = runTest {
        val seen = (1..SEEDS).associateWith { seed ->
            val shown = mutableListOf<Cached<CatalogueStarts<StaffEdge>>>()
            withStarts(UnevenDispatcher(this, seed)) {
                val answer = Result.success(FetchedStarts(pages, SECTION))
                val showing = scope.launch { starts().items(count = 15, showAdult = false) { answer }.toList(shown) }
                scope.testScheduler.advanceUntilIdle()
                showing.cancelAndJoin()
            }
            shown.filterIsInstance<Cached.Content<CatalogueStarts<StaffEdge>>>()
                .map { it.value.lists.keys to it.value.section }
                .distinct()
        }

        assertEquals(seen.mapValues { listOf(LABELS.toSet() to SECTION) }, seen)
    }

    @Test
    fun openingThemStampsWhenTheyWereUsed() = runStartsTest {
        open()
        scope.advanceTimeBy(1.hours)

        open()

        assertEquals(listOf(TestStart + 1.hours), LABELS.map { key(it)?.lastUsedAt }.distinct())
        assertEquals(TestStart, key("media")?.fetchedAt)
    }

    @Test
    fun anEdgeThatCannotBeReadIsNone() {
        val staff = StaffEdge("Director")
        val item = media(1).copy(edge = edgeToJson(StaffEdge.serializer(), staff))

        assertEquals(staff, item.edge(StaffEdge.serializer()))
        assertNull(item.edge(RelationEdge.serializer()))
        assertNull(item.copy(edge = null).edge(StaffEdge.serializer()))
    }

    private fun runStartsTest(test: suspend StartsTest.() -> Unit): TestResult = runTest {
        withStarts(StandardTestDispatcher(testScheduler), test)
    }

    /** As [runStartsTest], with the database on [dispatcher]. */
    private suspend fun TestScope.withStarts(dispatcher: CoroutineDispatcher, test: suspend StartsTest.() -> Unit) {
        val database = inMemoryAppDatabase(TestDispatcherProvider(dispatcher))
        database.catalogueDao().upsert(media = listOf(media(MEDIA).card))
        StartsTest(this, database).test()
        database.close()
    }

    private class StartsTest(val scope: TestScope, val database: AppDatabase) {
        private val clock = scope.testClock()
        var fetches = 0
        var pages = mapOf(
            "media" to CataloguePage((1..4).map { media(it) }, hasNextPage = true),
            // Someone with two roles.
            "people" to CataloguePage(
                listOf("a", "b").map { CatalogueItem.Person(PersonCard(PersonKind.STAFF, 7, PersonName("P")), it) },
                hasNextPage = false,
            ),
            "none" to CataloguePage(emptyList(), hasNextPage = false),
        )

        val section = StoredMediaSection(MEDIA, STATS_SECTION, StaffEdge.serializer(), database)

        fun starts() = CatalogueListStarts(LABELS, section, TTL, database, clock)

        /** Opens the lists, waits until nothing is fetched, and gives the ids they show. */
        suspend fun open(count: Int = 15): Map<String, List<Int>> {
            val shown = starts().items(count, showAdult = false) {
                fetches++
                Result.success(FetchedStarts(pages, SECTION))
            }.first { it is Cached.Content && !it.refreshing } as Cached.Content
            return shown.value.lists.mapValues { (_, start) ->
                start.items.map {
                    when (it) {
                        is CatalogueItem.Media -> it.card.id
                        is CatalogueItem.Person -> it.card.id
                    }
                }
            }
        }

        suspend fun key(label: String) = database.remoteKeyDao().remoteKey(label)
    }
}

private val LABELS = listOf("media", "people", "none")
private val TTL = 12.hours

/** How many orders of reading are tried. Only about one in 70 reads the lists well before the section. */
private const val SEEDS = 400

/** The media whose page has these lists and this section. What the section holds is up to its Feature. */
private const val MEDIA = 100
private val SECTION = StaffEdge("Director")

private fun media(id: Int, isAdult: Boolean = false) = CatalogueItem.Media(
    MediaCard(
        id = id,
        type = MediaType.ANIME,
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
    ),
)
