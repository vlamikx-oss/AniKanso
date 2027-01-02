// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.database

import androidx.room3.ColumnTypeConverters
import androidx.room3.ConstructedBy
import androidx.room3.DaoReturnTypeConverters
import androidx.room3.Database
import androidx.room3.RoomDatabase
import androidx.room3.RoomDatabaseConstructor
import androidx.room3.paging.PagingSourceDaoReturnTypeConverter

/**
 * The app's one database. Repositories read it to work offline (ADR-0007).
 *
 * Changing an entity changes the schema. Once 0.1.0 is released, raise [SCHEMA_VERSION] with it and add a migration: an
 * `AutoMigration` here, or a hand-written one in [Migrations] (ADR-0078). Until then version 1 changes freely, and a
 * developer's install clears its data.
 */
@Database(
    entities = [
        MediaEntity::class,
        MediaDetailEntity::class,
        MediaSectionEntity::class,
        PersonEntity::class,
        PagedListItemEntity::class,
        RemoteKeyEntity::class,
        SnapshotEntity::class,
        ViewerEntity::class,
        LibraryEntryEntity::class,
        LibraryMediaEntity::class,
        LibraryMediaGenreEntity::class,
        CustomListMembershipEntity::class,
        LibrarySyncEntity::class,
        PendingEditEntity::class,
        AiringScheduleEntity::class,
        FavouriteEntity::class,
        FavouriteSyncEntity::class,
        NotificationEntity::class,
        NotificationStateEntity::class,
    ],
    version = SCHEMA_VERSION,
)
@ColumnTypeConverters(Converters::class, DetailConverters::class)
// A DAO may return a Paging `PagingSource`.
@DaoReturnTypeConverters(PagingSourceDaoReturnTypeConverter::class)
@ConstructedBy(AppDatabaseConstructor::class)
abstract class AppDatabase :
    RoomDatabase(),
    AiringScheduleDaos,
    FavouriteDaos,
    NotificationDaos {
    abstract fun catalogueDao(): CatalogueDao

    abstract fun pagedListDao(): PagedListDao

    abstract fun remoteKeyDao(): RemoteKeyDao

    abstract fun snapshotDao(): SnapshotDao

    abstract fun statsWriteDao(): StatsWriteDao

    abstract fun viewerDao(): ViewerDao

    abstract fun viewerWriteDao(): ViewerWriteDao

    abstract fun libraryDao(): LibraryDao

    abstract fun libraryWriteDao(): LibraryWriteDao

    abstract fun libraryEditWriteDao(): LibraryEditWriteDao

    abstract fun sessionDataDao(): SessionDataDao
}

/** Room generates the `actual` for each target. It creates the database without reflection. */
@Suppress("KotlinNoActualForExpect")
internal expect object AppDatabaseConstructor : RoomDatabaseConstructor<AppDatabase> {
    override fun initialize(): AppDatabase
}

/** The version of the schema that the entities describe. `schemas/` holds a file for each. */
internal const val SCHEMA_VERSION = 1

/** The database file's name. Each platform decides which folder it is in. */
internal const val DATABASE_FILE_NAME = "anikanso.db"
