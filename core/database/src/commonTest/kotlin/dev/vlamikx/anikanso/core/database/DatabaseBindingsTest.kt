// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.database

import dev.vlamikx.anikanso.core.common.BuildInfo
import dev.vlamikx.anikanso.core.testing.TestDispatcherProvider
import dev.vlamikx.anikanso.core.testing.TestStart
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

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
}
