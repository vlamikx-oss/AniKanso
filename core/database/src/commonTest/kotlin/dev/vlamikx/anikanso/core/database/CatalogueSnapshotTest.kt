// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.database

import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.common.Cached
import dev.vlamikx.anikanso.core.testing.TestDispatcherProvider
import dev.vlamikx.anikanso.core.testing.TestStart
import dev.vlamikx.anikanso.core.testing.testClock
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestResult
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours

/** One snapshot on real Room and the virtual clock. `CachedTest` has the rest of what `cached` does. */
class CatalogueSnapshotTest {

    @Test
    fun itIsStoredAsJsonAndReadBackUntilItsTtlEnds() = runSnapshotTest {
        answers += Result.success(listOf("Drama", "Slice of Life"))
        answers += Result.success(listOf("Comedy"))

        assertEquals(Cached.Content(listOf("Drama", "Slice of Life"), refreshing = false), settled())
        assertEquals("""["Drama","Slice of Life"]""", row()?.json)
        delay(6.days)
        settled()
        assertEquals(1, answers.size)

        delay(1.days)
        assertEquals(Cached.Content(listOf("Comedy"), refreshing = false), settled())
        assertEquals(TestStart + 7.days, row()?.fetchedAt)
    }

    @Test
    fun openingItIsStampedAndNoFetch() = runSnapshotTest {
        answers += Result.success(listOf("Drama"))
        settled()

        delay(3.hours)
        settled()

        assertEquals(TestStart, row()?.fetchedAt)
        assertEquals(TestStart + 3.hours, row()?.lastOpenedAt)
    }

    @Test
    fun aFailureKeepsWhatIsStored() = runSnapshotTest {
        val error = AppError.Network()
        answers += Result.success(listOf("Drama"))
        answers += Result.failure(error)
        settled()

        assertEquals(Cached.Content(listOf("Drama"), refreshing = false, error), settled(force = true))
        assertEquals("""["Drama"]""", row()?.json)
    }

    /** As after an update of the app that stores it in another way. */
    @Test
    fun oneThatCannotBeReadIsFetchedAgain() = runSnapshotTest {
        database.snapshotDao().upsert(SnapshotEntity(KEY, """{"old":1}""", TestStart, TestStart))
        answers += Result.success(listOf("Drama"))

        assertEquals(Cached.Content(listOf("Drama"), refreshing = false), settled())
    }

    @Test
    fun theViewersStatsAreNotTheCatalogues() = runSnapshotTest {
        assertFailsWith<IllegalArgumentException> { snapshot(VIEWER_STATS_KEY) }
    }

    private fun runSnapshotTest(test: suspend SnapshotTest.() -> Unit): TestResult = runTest {
        val dispatchers = TestDispatcherProvider(StandardTestDispatcher(testScheduler))
        val database = inMemoryAppDatabase(dispatchers)
        val answers = ArrayDeque<Result<List<String>>>()
        val clock = testClock()
        SnapshotTest(database, answers) { key ->
            val names = ListSerializer(String.serializer())
            CatalogueSnapshot(key, names, ttl = 7.days, database, clock, dispatchers)
        }.test()
        database.close()
    }

    private class SnapshotTest(
        val database: AppDatabase,
        val answers: ArrayDeque<Result<List<String>>>,
        val snapshot: (key: String) -> CatalogueSnapshot<List<String>>,
    ) {
        /** What it shows once nothing is being fetched. */
        suspend fun settled(force: Boolean = false): Cached<List<String>> = snapshot(KEY)
            .value(force) { answers.removeFirst() }
            .first { it is Cached.Failed || (it is Cached.Content && !it.refreshing) }

        suspend fun row(): SnapshotEntity? = database.snapshotDao().snapshot(KEY).first()
    }

    private companion object {
        const val KEY = "genres-tags"
    }
}
