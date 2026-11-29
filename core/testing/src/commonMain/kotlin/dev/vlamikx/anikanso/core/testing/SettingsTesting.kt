// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.testing

import androidx.datastore.core.okio.OkioStorage
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.PreferencesSerializer
import dev.vlamikx.anikanso.core.datastore.SettingsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.job
import okio.Path.Companion.toPath
import okio.fakefilesystem.FakeFileSystem
import kotlin.random.Random

/**
 * A settings file in memory, for a test of code that keeps settings. It is a real DataStore file, only not on the
 * disk.
 *
 * ```
 * val file = InMemorySettingsFile()
 * file.withStore { store -> SettingsRepositoryImpl(store).setTheme(ThemeSetting.Dark) }
 * // The app restarted:
 * val theme = file.withStore { store -> SettingsRepositoryImpl(store).theme().first() }
 * ```
 */
class InMemorySettingsFile {

    private val fileSystem = FakeFileSystem()

    // DataStore refuses a second open store on a path in the same process, whatever the file system. Tests run side
    // by side in one process, so each file gets a path of its own.
    private val path = "/settings-${Random.nextLong().toULong()}.preferences_pb".toPath()

    /**
     * Opens the file the way the app does when it starts, runs [block] with it, and closes it again. Opening it once
     * more afterwards is what the app does after a restart: it reads what the earlier [block] wrote.
     */
    suspend fun <T> withStore(block: suspend (SettingsStore) -> T): T {
        val context = currentCoroutineContext()
        val job = Job(parent = context.job)
        val dataStore = PreferenceDataStoreFactory.create(
            storage = OkioStorage(fileSystem, PreferencesSerializer) { path },
            scope = CoroutineScope(context + job),
        )
        return try {
            block(SettingsStore(dataStore))
        } finally {
            job.cancelAndJoin()
        }
    }
}
