// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.database

import androidx.room3.Room
import androidx.room3.RoomDatabase
import dev.vlamikx.anikanso.core.common.AppDirs
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import java.nio.file.Files

/**
 * On desktop the database is in the per-user data folder (ADR-0050). `AppDirs` doesn't create the folder, and SQLite
 * can't create a file in a folder that doesn't exist, so this creates it.
 */
@ContributesTo(AppScope::class)
@BindingContainer
actual object PlatformDatabaseBindings {

    @Provides
    fun platformDatabaseBuilder(appDirs: AppDirs): RoomDatabase.Builder<AppDatabase> {
        // Room's lock file happens to create the folder today too. This doesn't rely on that.
        Files.createDirectories(appDirs.data)
        return Room.databaseBuilder(
            name = appDirs.data.resolve(DATABASE_FILE_NAME).toString(),
            factory = AppDatabaseConstructor::initialize,
        )
    }
}
