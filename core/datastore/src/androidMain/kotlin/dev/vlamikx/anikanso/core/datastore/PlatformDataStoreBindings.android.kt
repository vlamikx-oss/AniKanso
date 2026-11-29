// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.datastore

import android.content.Context
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides

/**
 * On Android the settings are in the app's private `datastore` folder, where DataStore's own Android helpers put them
 * too. DataStore creates the folder.
 */
@ContributesTo(AppScope::class)
@BindingContainer
actual object PlatformDataStoreBindings {

    @Provides
    fun platformSettingsFile(context: Context): SettingsFile =
        SettingsFile(context.filesDir.resolve("datastore").resolve(SETTINGS_FILE_NAME).absolutePath)
}
