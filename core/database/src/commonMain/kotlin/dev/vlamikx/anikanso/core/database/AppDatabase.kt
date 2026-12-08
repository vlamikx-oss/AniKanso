// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.database

import androidx.room3.ConstructedBy
import androidx.room3.DaoReturnTypeConverters
import androidx.room3.Database
import androidx.room3.RoomDatabase
import androidx.room3.RoomDatabaseConstructor
import androidx.room3.paging.PagingSourceDaoReturnTypeConverter

/**
 * The app's one database. Repositories read it to work offline (ADR-0007).
 *
 * Changing an entity changes the schema: raise `version` in `@Database` and add a migration, or users lose what is stored.
 */
@Database(
    entities = [
        RemoteKeyEntity::class,
    ],
    version = 1,
)
// A DAO may return a Paging `PagingSource`.
@DaoReturnTypeConverters(PagingSourceDaoReturnTypeConverter::class)
@ConstructedBy(AppDatabaseConstructor::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun remoteKeyDao(): RemoteKeyDao
}

/** Room generates the `actual` for each target. It creates the database without reflection. */
@Suppress("KotlinNoActualForExpect")
internal expect object AppDatabaseConstructor : RoomDatabaseConstructor<AppDatabase> {
    override fun initialize(): AppDatabase
}

/** The database file's name. Each platform decides which folder it is in. */
internal const val DATABASE_FILE_NAME = "anikanso.db"
