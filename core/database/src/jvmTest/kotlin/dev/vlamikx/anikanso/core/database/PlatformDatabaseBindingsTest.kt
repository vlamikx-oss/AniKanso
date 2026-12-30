// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.database

import androidx.sqlite.SQLiteDriver
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import dev.vlamikx.anikanso.core.common.AppDirs
import dev.vlamikx.anikanso.core.testing.TestDispatcherProvider
import dev.vlamikx.anikanso.core.testing.TestStart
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

    // On Linux without the XDG variables `AppDirs.resolve` gives `~/.local/share/anikanso` for the data folder. None
    // of the folders exist yet. An XDG variable would have to be a `/` path, which a temporary folder isn't on Windows.
    private val appDirs = AppDirs.resolve(
        folderName = "anikanso",
        env = { null },
        systemProperty = mapOf("os.name" to "Linux", "user.home" to home.toString())::get,
    )

    private val nextPage = RemoteKeyEntity("items", nextPage = 2, fetchedAt = TestStart, lastUsedAt = TestStart)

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

        val file = home.resolve(".local/share/anikanso/anikanso.db")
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

    @Test
    fun `a new database file has its tables when the first query is cancelled`() = runTest {
        val driver = OpeningDriver()
        val database = openDatabase(driver)

        driver.cancelTheFirstQuery(database)
        database.remoteKeyDao().upsert(nextPage)

        assertEquals(nextPage, database.remoteKeyDao().remoteKey("items"))
        database.close()
        driver.closeAll()
    }

    @Test
    fun `what is in the database file is still there when the first query is cancelled`() = runTest {
        openDatabase().run {
            remoteKeyDao().upsert(nextPage)
            close()
        }
        val driver = OpeningDriver()
        val reopened = openDatabase(driver)

        driver.cancelTheFirstQuery(reopened)

        assertEquals(nextPage, reopened.remoteKeyDao().remoteKey("items"))
        reopened.close()
        driver.closeAll()
    }

    /** Opens the database the way the desktop app does. */
    private fun TestScope.openDatabase(driver: SQLiteDriver = BundledSQLiteDriver()): AppDatabase =
        PlatformDatabaseBindings.platformDatabaseBuilder(appDirs)
            .buildAppDatabase(TestDispatcherProvider(StandardTestDispatcher(testScheduler)), driver)
}
