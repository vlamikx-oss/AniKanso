// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.datastore

import dev.vlamikx.anikanso.core.common.AppDirs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import java.nio.file.Path
import kotlin.io.path.ExperimentalPathApi
import kotlin.io.path.createTempDirectory
import kotlin.io.path.deleteRecursively
import kotlin.io.path.exists
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PlatformDataStoreBindingsTest {

    private val home: Path = createTempDirectory("anikanso-home")

    // On Linux without the XDG variables `AppDirs.resolve` gives `~/.config/anikanso` for the config folder. None of
    // the folders exist yet. An XDG variable would have to be a `/` path, which a temporary folder isn't on Windows.
    private val appDirs = AppDirs.resolve(
        folderName = "anikanso",
        env = { null },
        systemProperty = mapOf("os.name" to "Linux", "user.home" to home.toString())::get,
    )

    private val greeting = Setting(name = "greeting", default = "hello", encode = { it }, decode = { it })

    @AfterTest
    @OptIn(ExperimentalPathApi::class)
    fun deleteHome() {
        home.deleteRecursively()
    }

    @Test
    fun `on desktop the settings file is in the per-user config folder, which it creates`() = runTest {
        withSettings { store -> store.set(greeting, "ahoy").getOrThrow() }

        val file = home.resolve(".config/anikanso/settings.preferences_pb")
        assertTrue(file.exists(), "No settings file at $file.")
    }

    @Test
    fun `on desktop a setting is still there when the app opens the settings again`() = runTest {
        withSettings { store -> store.set(greeting, "ahoy").getOrThrow() }

        val reopened = withSettings { store -> store.value(greeting).first() }

        assertEquals("ahoy", reopened)
    }

    /**
     * Opens the settings the way the desktop app does, runs [block], and closes them again. Only one store may have
     * the file open at a time, as in the app, so the next call reads what this one wrote.
     */
    private suspend fun <T> TestScope.withSettings(block: suspend (SettingsStore) -> T): T {
        val job = Job(parent = coroutineContext.job)
        val store =
            openSettingsStore(
                PlatformDataStoreBindings.platformSettingsFile(appDirs),
                CoroutineScope(coroutineContext + job),
            )
        return try {
            block(store)
        } finally {
            job.cancelAndJoin()
        }
    }
}
