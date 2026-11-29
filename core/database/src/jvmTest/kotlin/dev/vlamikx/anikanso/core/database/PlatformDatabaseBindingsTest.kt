// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.database

import dev.vlamikx.anikanso.core.common.AppDirs
import dev.vlamikx.anikanso.core.testing.TestDispatcherProvider
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import java.nio.file.Path
import kotlin.io.path.ExperimentalPathApi
import kotlin.io.path.createTempDirectory
import kotlin.io.path.deleteRecursively
import kotlin.io.path.exists
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PlatformDatabaseBindingsTest {

    private val home: Path = createTempDirectory("anikanso-home")

    // On Linux `AppDirs.resolve` gives `$XDG_DATA_HOME/anikanso` for the data folder. None of the folders exist yet.
    private val appDirs = AppDirs.resolve(
        folderName = "anikanso",
        env = mapOf("XDG_DATA_HOME" to home.resolve("share").toString())::get,
        systemProperty = mapOf("os.name" to "Linux", "user.home" to home.toString())::get,
    )

    private val nextPage = RemoteKeyEntity("items", nextPage = 2)

    @AfterTest
    @OptIn(ExperimentalPathApi::class)
    fun deleteHome() {
        home.deleteRecursively()
    }

    @Test
    fun `on desktop the database file is in the per-user data folder, which it creates`() = runTest {
        val database = openDatabase()

        database.remoteKeyDao().upsert(nextPage)
        database.close()

        val file = home.resolve("share/anikanso/anikanso.db")
        assertTrue(file.exists(), "No database file at $file.")
    }

    @Test
    fun `on desktop what is cached is still there when the app opens the database again`() = runTest {
        openDatabase().run {
            remoteKeyDao().upsert(nextPage)
            close()
        }

        val reopened = openDatabase()

        assertEquals(nextPage, reopened.remoteKeyDao().remoteKey("items"))
        reopened.close()
    }

    /** Opens the database the way the desktop app does. */
    private fun TestScope.openDatabase(): AppDatabase = PlatformDatabaseBindings.platformDatabaseBuilder(appDirs)
        .buildAppDatabase(TestDispatcherProvider(StandardTestDispatcher(testScheduler)))
}
