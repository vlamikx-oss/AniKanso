// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.core.IOException
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.common.mapFailure
import dev.vlamikx.anikanso.core.common.runSuspendCatching
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.retryWhen
import okio.Path.Companion.toPath
import kotlin.time.Duration.Companion.seconds

/** How long a read of the settings file that failed waits before the next try. */
private val READ_RETRY_DELAY = 1.seconds

/**
 * One setting in the settings file. It is kept as a string under [name]: [encode] writes a value, and [decode] reads
 * it back. A setting that was never set reads as [default], and so does a string [decode] doesn't know (it returns
 * null), such as one an older or newer version of the app wrote.
 *
 * [name] and the strings [encode] writes are in the file of every installed app, so changing one loses what the user
 * chose.
 */
class Setting<T>(
    val name: String,
    val default: T,
    private val encode: (T) -> String,
    private val decode: (String) -> T?,
) {

    /**
     * A setting with a fixed set of values, each kept as its string in [storedValues], which must name every value. The
     * strings are the setting's own rather than an enum's names, so renaming a constant can't lose what users picked.
     */
    constructor(name: String, default: T, storedValues: Map<T, String>) : this(
        name = name,
        default = default,
        encode = { value -> storedValues.getValue(value) },
        decode = { stored -> storedValues.entries.firstOrNull { it.value == stored }?.key },
    )

    internal val key = stringPreferencesKey(name)

    internal fun read(preferences: Preferences): T = preferences[key]?.let(decode) ?: default

    internal fun write(preferences: MutablePreferences, value: T) {
        preferences[key] = encode(value)
    }
}

/**
 * The app's settings: small values the user chose, never blobs (ADR-0008). The graph holds one, because only one may
 * have the file open.
 */
class SettingsStore(private val dataStore: DataStore<Preferences>) {

    /**
     * [setting]'s value now, and again each time it changes. While the file can't be read it reads as if nothing was
     * set, so the app still starts, and the file is read again every [READ_RETRY_DELAY] until it can be.
     */
    fun <T> value(setting: Setting<T>): Flow<T> = dataStore.data
        .retryWhen { error, attempt ->
            if (error !is IOException) return@retryWhen false
            if (attempt == 0L) emit(emptyPreferences())
            delay(READ_RETRY_DELAY)
            true
        }
        .map(setting::read)
        .distinctUntilChanged()

    /** Writes [value] to the file. A failure is an `AppError.Unknown`, and the setting keeps its old value. */
    suspend fun <T> set(setting: Setting<T>, value: T): Result<Unit> =
        runSuspendCatching { dataStore.edit { preferences -> setting.write(preferences, value) } }
            .map { }
            .mapFailure { AppError.Unknown(it) }
}

/**
 * Opens the settings in [file]. The store works in [scope] and closes the file when [scope] ends. A file that isn't a
 * settings file, such as one cut short when the disk filled up, is replaced by an empty one rather than stopping the
 * app.
 */
fun openSettingsStore(file: SettingsFile, scope: CoroutineScope): SettingsStore = SettingsStore(
    PreferenceDataStoreFactory.createWithPath(
        corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
        scope = scope,
        produceFile = { file.path.toPath() },
    ),
)

/** Where the settings file is: an absolute path, which the platform's bindings pick. */
class SettingsFile(val path: String)

/** The file's name. DataStore's own Android helpers name a Preferences file this way too. */
internal const val SETTINGS_FILE_NAME = "settings.preferences_pb"
