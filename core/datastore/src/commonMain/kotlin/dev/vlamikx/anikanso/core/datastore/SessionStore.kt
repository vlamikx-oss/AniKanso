// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.core.Storage
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.common.mapFailure
import dev.vlamikx.anikanso.core.common.runSuspendCatching
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first

/**
 * The session file: the Viewer's token and whose it is, apart from the settings, because it is a secret and stays out
 * of backups (ADR-0069). The `auth` Feature owns the names in it. The graph holds one, because only one may have the
 * file open.
 */
class SessionStore(private val dataStore: DataStore<Preferences>) {

    /** What the file holds now. A failure is an `AppError.Unknown`. */
    suspend fun read(): Result<Preferences> =
        runSuspendCatching { dataStore.data.first() }.mapFailure { AppError.Unknown(it) }

    /** Makes every change of [transform] in one write. A failure is an `AppError.Unknown`, and nothing changes. */
    suspend fun edit(transform: (MutablePreferences) -> Unit): Result<Unit> =
        runSuspendCatching { dataStore.edit { preferences -> transform(preferences) } }
            .map { }
            .mapFailure { AppError.Unknown(it) }
}

/**
 * Opens the session in [file]. The store works in [scope] and closes the file when [scope] ends. A file that can't be
 * understood, or decrypted, is replaced by an empty one: that costs the Viewer a login and nothing else.
 */
fun openSessionStore(file: SessionFile, scope: CoroutineScope): SessionStore = SessionStore(
    PreferenceDataStoreFactory.create(
        storage = file.storage,
        corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
        scope = scope,
    ),
)

/** Where the session file is and how the platform protects it, which the platform's bindings pick. */
class SessionFile(internal val storage: Storage<Preferences>)

/** The file's name. On Android it is also what the encryption ties the file's content to, so it never changes. */
internal const val SESSION_FILE_NAME = "session.preferences_pb"
