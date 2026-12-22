// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.database

import androidx.room3.testing.MigrationTestHelper
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import dev.vlamikx.anikanso.core.common.AppDirs
import dev.vlamikx.anikanso.core.testing.TestDispatcherProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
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
        val appDirs = AppDirs.resolve(
            folderName = "anikanso",
            env = { null },
            systemProperty = mapOf("os.name" to "Linux", "user.home" to folder.toString())::get,
        )
        appDirs.data.createDirectories()
        migrationHelper(appDirs.data.resolve(DATABASE_FILE_NAME)).createDatabase(version = 1).close()

        val database = PlatformDatabaseBindings.platformDatabaseBuilder(appDirs)
            .buildAppDatabase(TestDispatcherProvider(StandardTestDispatcher(testScheduler)))
        database.catalogueDao().upsert(media = listOf(fullMedia))

        assertEquals(fullMedia, database.catalogueDao().media(fullMedia.id, showAdult = false).first()?.toCard())
        database.close()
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
