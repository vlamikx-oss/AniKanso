// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.database

import dev.vlamikx.anikanso.core.testing.TestDispatcherProvider
import dev.vlamikx.anikanso.core.testing.TestStart
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestResult
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.hours

class StatsWriteDaoTest {

    @Test
    fun newerStatsReplaceTheOlderOnes() = runStatsTest { database ->
        database.viewerWriteDao().replace(testViewer)
        database.statsWriteDao().replace(testViewer.id, json = "old", fetchedAt = TestStart)

        val later = TestStart + 1.hours
        database.statsWriteDao().replace(testViewer.id, json = "new", fetchedAt = later)

        assertEquals(
            SnapshotEntity(VIEWER_STATS_KEY, json = "new", fetchedAt = later, lastOpenedAt = later),
            database.snapshotDao().snapshot(VIEWER_STATS_KEY).first(),
        )
    }

    @Test
    fun statsThatArriveAfterALogoutOrForSomeoneElseAreNotStored() = runStatsTest { database ->
        database.statsWriteDao().replace(testViewer.id, json = "{}", fetchedAt = TestStart)
        assertNull(database.snapshotDao().snapshot(VIEWER_STATS_KEY).first())

        database.viewerWriteDao().replace(testViewer)
        database.statsWriteDao().replace(testViewer.id + 1, json = "{}", fetchedAt = TestStart)
        assertNull(database.snapshotDao().snapshot(VIEWER_STATS_KEY).first())
    }

    private fun runStatsTest(test: suspend (AppDatabase) -> Unit): TestResult = runTest {
        val database = inMemoryAppDatabase(TestDispatcherProvider(StandardTestDispatcher(testScheduler)))
        test(database)
        database.close()
    }
}
