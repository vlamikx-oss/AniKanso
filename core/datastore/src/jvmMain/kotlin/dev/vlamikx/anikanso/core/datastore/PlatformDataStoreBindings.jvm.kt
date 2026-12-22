// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.datastore

import androidx.datastore.core.okio.OkioStorage
import androidx.datastore.preferences.core.PreferencesSerializer
import dev.vlamikx.anikanso.core.common.AppDirs
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Provides
import okio.Path.Companion.toOkioPath

/** On desktop both files are in the per-user config folder (ADR-0008, ADR-0050). DataStore creates the folder. */
@ContributesTo(AppScope::class)
@BindingContainer
actual object PlatformDataStoreBindings {

    @Provides
    fun platformSettingsFile(appDirs: AppDirs): SettingsFile =
        SettingsFile(appDirs.config.resolve(SETTINGS_FILE_NAME).toString())

    /** Not encrypted, because a key kept next to the file would hide nothing. Only its owner can read it (ADR-0069). */
    @Provides
    fun platformSessionFile(appDirs: AppDirs): SessionFile = SessionFile(
        OkioStorage(OwnerOnlyFileSystem(), PreferencesSerializer) {
            appDirs.config.resolve(SESSION_FILE_NAME).toOkioPath()
        },
    )
}
