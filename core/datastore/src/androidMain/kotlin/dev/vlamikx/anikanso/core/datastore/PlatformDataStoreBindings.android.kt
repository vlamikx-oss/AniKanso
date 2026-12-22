// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.datastore

import android.content.Context
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import java.io.File

/**
 * On Android both files are in the app's private `datastore` folder, where DataStore's own Android helpers put theirs
 * too. DataStore creates the folder. The backup rules in `:app:android` name the settings file by this path.
 */
@ContributesTo(AppScope::class)
@BindingContainer
actual object PlatformDataStoreBindings {

    @Provides
    fun platformSettingsFile(context: Context): SettingsFile =
        SettingsFile(context.dataStoreFile(SETTINGS_FILE_NAME).absolutePath)

    /** Encrypted with a key that never leaves the Android Keystore (ADR-0069). */
    @Provides
    fun platformSessionFile(context: Context): SessionFile =
        encryptedSessionFile(context.dataStoreFile(SESSION_FILE_NAME), KeystoreAead(SESSION_KEY_ALIAS))
}

private fun Context.dataStoreFile(name: String): File = filesDir.resolve("datastore").resolve(name)
