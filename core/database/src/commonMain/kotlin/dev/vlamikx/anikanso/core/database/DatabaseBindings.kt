// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.database

import androidx.room3.Room
import androidx.room3.RoomDatabase
import androidx.sqlite.SQLiteDriver
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import dev.vlamikx.anikanso.core.common.BuildInfo
import dev.vlamikx.anikanso.core.common.DispatcherProvider
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn

/**
 * Gives the dependency graph one [AppDatabase] and its DAOs. The file's builder comes from `PlatformDatabaseBindings`,
 * which only decides where the file lives.
 */
@ContributesTo(AppScope::class)
@BindingContainer
object DatabaseBindings {

    /**
     * The database file. The offline sample gets an empty database in memory instead, so its sample data never
     * replaces what the live app cached (ADR-0070). It never creates [platformBuilder], so it doesn't touch the file.
     */
    @Provides
    @SingleIn(AppScope::class)
    fun provideAppDatabase(
        buildInfo: BuildInfo,
        platformBuilder: () -> RoomDatabase.Builder<AppDatabase>,
        dispatchers: DispatcherProvider,
    ): AppDatabase = if (buildInfo.offlineSample) {
        inMemoryAppDatabase(
            dispatchers,
        )
    } else {
        platformBuilder().buildAppDatabase(dispatchers)
    }
}

/**
 * An empty database that lives in memory and is gone once closed. The offline sample runs on one, and so does a
 * repository test, which then runs against the real queries. A test closes it at its end, once no query can run any more:
 * Room frees the connection under one that does, which can crash the process.
 */
fun inMemoryAppDatabase(dispatchers: DispatcherProvider): AppDatabase =
    inMemoryAppDatabase(dispatchers, BundledSQLiteDriver())

/** The same database, opened with [driver]. [KeptConnectionDriver] keeps a connection that Room drops as it opens. */
internal fun inMemoryAppDatabase(dispatchers: DispatcherProvider, driver: SQLiteDriver): AppDatabase =
    Room.inMemoryDatabaseBuilder(AppDatabaseConstructor::initialize)
        .buildAppDatabase(dispatchers, KeptConnectionDriver(driver))

/**
 * What every platform shares: the bundled SQLite (ADR-0007) unless a test gives another [driver], queries on the I/O
 * dispatcher, and the migrations. There is no destructive fallback, in any build: the database holds edits that AniList
 * doesn't have yet (ADR-0078).
 */
internal fun RoomDatabase.Builder<AppDatabase>.buildAppDatabase(
    dispatchers: DispatcherProvider,
    driver: SQLiteDriver = BundledSQLiteDriver(),
): AppDatabase =
    setDriver(driver)
        .setQueryCoroutineContext(dispatchers.io)
        .apply { Migrations.all.forEach { addMigrations(it) } }
        .build()
