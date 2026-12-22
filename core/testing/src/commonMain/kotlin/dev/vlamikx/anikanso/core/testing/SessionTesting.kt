// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.testing

import androidx.datastore.core.okio.OkioStorage
import androidx.datastore.preferences.core.PreferencesSerializer
import dev.vlamikx.anikanso.core.datastore.SessionFile
import dev.vlamikx.anikanso.core.datastore.SessionStore
import dev.vlamikx.anikanso.core.datastore.openSessionStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.job
import okio.Path.Companion.toPath
import okio.fakefilesystem.FakeFileSystem
import kotlin.random.Random

/** A session file in memory, for a test of code that keeps the Viewer's login: [InMemorySettingsFile]'s counterpart. */
class InMemorySessionFile {

    private val fileSystem = FakeFileSystem()

    // A path of its own, for the reason `InMemorySettingsFile` gives.
    private val path = "/session-${Random.nextLong().toULong()}.preferences_pb".toPath()

    /** Opens the file the way the app does when it starts, runs [block] with it, and closes it again. */
    suspend fun <T> withStore(block: suspend (SessionStore) -> T): T {
        val context = currentCoroutineContext()
        val job = Job(parent = context.job)
        val file = SessionFile(OkioStorage(fileSystem, PreferencesSerializer) { path })
        return try {
            block(openSessionStore(file, CoroutineScope(context + job)))
        } finally {
            job.cancelAndJoin()
        }
    }

    /** Makes the file unreadable, as it is once the key it was encrypted with is gone. */
    fun garble() = fileSystem.write(path) { writeUtf8("This isn't a session file.") }
}
