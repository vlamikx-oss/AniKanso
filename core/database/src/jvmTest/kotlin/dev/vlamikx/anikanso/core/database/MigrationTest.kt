// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.database

import androidx.room3.testing.MigrationTestHelper
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import dev.vlamikx.anikanso.core.common.AppDirs
import dev.vlamikx.anikanso.core.testing.TestDispatcherProvider
import dev.vlamikx.anikanso.core.testing.TestStart
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import java.nio.file.Path
import kotlin.io.path.ExperimentalPathApi
import kotlin.io.path.Path
import kotlin.io.path.createDirectories
import kotlin.io.path.createTempDirectory
import kotlin.io.path.deleteRecursively
import kotlin.io.path.listDirectoryEntries
import kotlin.io.path.nameWithoutExtension
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * What a released app stored survives an update (ADR-0078). A new version of the schema needs no new test here, but a
 * hand-written migration gets one that checks its data.
 */
class MigrationTest {

    private val folder: Path = createTempDirectory("anikanso-migration")
    private val schemas = Path(checkNotNull(System.getProperty("anikanso.roomSchemas")) { "Run through Gradle." })

    @AfterTest
    @OptIn(ExperimentalPathApi::class)
    fun deleteFolder() {
        folder.deleteRecursively()
    }

    @Test
    fun `every version up to the current one has a committed schema`() {
        assertEquals((1..SCHEMA_VERSION).toList(), committedVersions())
    }

    @Test
    fun `every committed schema migrates to the current one`() = runTest {
        for (version in committedVersions()) {
            val helper = migrationHelper(folder.resolve("$version.db"))
            helper.createDatabase(version).close()

            helper.runMigrationsAndValidate(SCHEMA_VERSION, Migrations.all).close()
        }
    }

    @Test
    fun `the app opens the database file of version 1`() = runTest {
        val database = openInApp { helper -> helper.createDatabase(version = 1).close() }

        database.catalogueDao().upsert(media = listOf(fullMedia))

        assertEquals(fullMedia, database.catalogueDao().media(fullMedia.id, showAdult = false).first()?.toCard())
        database.close()
    }

    /** Nothing else has it, so losing it would lose what the Viewer did (ADR-0078). */
    @Test
    fun `a Pending edit survives the update`() = runTest {
        val database = openInApp { helper ->
            helper.createDatabase(version = 1).use { connection ->
                connection.execSQL(
                    "INSERT INTO pending_edit (mediaId, field, base, value, editedAt) VALUES " +
                        "(${testPendingEdit.mediaId}, 'PROGRESS', '3', '4', ${TestStart.toEpochMilliseconds()})",
                )
            }
        }

        assertEquals(listOf(testPendingEdit), database.libraryEditWriteDao().pending())
        database.close()
    }

    /** Without it, what aired around the update would never be posted, and the Inbox would count what was seen. */
    @Test
    fun `what the notifications have told survives the update`() = runTest {
        val database = openInApp { helper ->
            helper.createDatabase(version = 1).use { connection ->
                val (postedThrough, seenAt, inboxFetchedAt) = with(testNotificationState) {
                    listOf(postedThrough, seenAt, inboxFetchedAt).map { it?.toEpochMilliseconds() }
                }
                connection.execSQL(
                    "INSERT INTO notification_state (id, postedThrough, seenAt, inboxFetchedAt) VALUES " +
                        "(0, $postedThrough, $seenAt, $inboxFetchedAt)",
                )
            }
        }

        assertEquals(testNotificationState, database.notificationStateDao().state())
        database.close()
    }

    /** The app's own database, on the file that [create] makes as an older version of the app would. */
    private suspend fun TestScope.openInApp(create: suspend (MigrationTestHelper) -> Unit): AppDatabase {
        val appDirs = AppDirs.resolve(
            folderName = "anikanso",
            env = { null },
            systemProperty = mapOf("os.name" to "Linux", "user.home" to folder.toString())::get,
        )
        appDirs.data.createDirectories()
        create(migrationHelper(appDirs.data.resolve(DATABASE_FILE_NAME)))

        return PlatformDatabaseBindings.platformDatabaseBuilder(appDirs)
            .buildAppDatabase(TestDispatcherProvider(StandardTestDispatcher(testScheduler)))
    }

    private fun committedVersions(): List<Int> = schemas.resolve(checkNotNull(AppDatabase::class.qualifiedName))
        .listDirectoryEntries("*.json")
        .map { it.nameWithoutExtension.toInt() }
        .sorted()

    private fun migrationHelper(file: Path) = MigrationTestHelper(
        schemaDirectoryPath = schemas,
        databasePath = file,
        driver = BundledSQLiteDriver(),
        databaseClass = AppDatabase::class,
        databaseFactory = AppDatabaseConstructor::initialize,
    )
}
