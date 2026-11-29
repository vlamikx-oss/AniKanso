// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.database

import android.content.Context
import androidx.room3.Room
import androidx.room3.RoomDatabase
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides

/** On Android the database is in the app's private databases folder, which the system creates. */
@ContributesTo(AppScope::class)
@BindingContainer
actual object PlatformDatabaseBindings {

    @Provides
    fun platformDatabaseBuilder(context: Context): RoomDatabase.Builder<AppDatabase> = Room.databaseBuilder(
        context = context,
        name = context.getDatabasePath(DATABASE_FILE_NAME).absolutePath,
        factory = AppDatabaseConstructor::initialize,
    )
}
