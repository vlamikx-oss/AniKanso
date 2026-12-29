// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.database

import dev.vlamikx.anikanso.core.common.BuildInfo
import dev.vlamikx.anikanso.core.testing.TestDispatcherProvider
import dev.vlamikx.anikanso.core.testing.TestStart
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class) // Running what is due now.
class DatabaseBindingsTest {

    @Test
    fun theOfflineSampleNeverOpensTheDatabaseFileOfTheLiveApp() = runTest {
        val database = DatabaseBindings.provideAppDatabase(
            buildInfo = BuildInfo(
                debug = false,
                offlineSample = true,
                aniListClientId = "1",
                versionName = "0.1.0",
                versionCode = 1000,
            ),
            platformBuilder = { error("The offline sample opened the database file, where the live app's cache is.") },
            dispatchers = TestDispatcherProvider(StandardTestDispatcher(testScheduler)),
        )
        val cached = RemoteKeyEntity("items", nextPage = 2, fetchedAt = TestStart, lastUsedAt = TestStart)

        database.remoteKeyDao().upsert(cached)

        assertEquals(cached, database.remoteKeyDao().remoteKey("items"))
        database.close()
    }

    @Test
    fun theDatabaseInMemoryHasItsTablesWhenItsFirstQueryIsCancelled() = runTest {
        val driver = OpeningDriver()
        val database = inMemoryAppDatabase(TestDispatcherProvider(StandardTestDispatcher(testScheduler)), driver)
        val page = SnapshotEntity("home", json = "{}", fetchedAt = TestStart, lastOpenedAt = TestStart)

        driver.cancelTheFirstQuery(database)
        // Room sets this connection up a second time, so what it needs to tell an observer of a change is tested too.
        val shown = async { database.snapshotDao().snapshot("home").filterNotNull().first() }
        runCurrent()
        database.snapshotDao().upsert(page)

        assertEquals(page, shown.await())
        database.close()
        driver.closeAll()
    }
}
