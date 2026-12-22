// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.datastore

import androidx.datastore.preferences.core.preferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import co.touchlab.kermit.LogWriter
import co.touchlab.kermit.Logger
import co.touchlab.kermit.Severity
import dev.vlamikx.anikanso.core.common.AppDirs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.job
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import okio.Path.Companion.toOkioPath
import okio.buffer
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.attribute.PosixFilePermissions
import kotlin.io.path.ExperimentalPathApi
import kotlin.io.path.createTempDirectory
import kotlin.io.path.deleteRecursively
import kotlin.io.path.readText
import kotlin.io.path.writeText
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

class DesktopSessionFileTest {

    private val home: Path = createTempDirectory("anikanso-home")
    private val appDirs =
        AppDirs(data = home.resolve("data"), config = home.resolve("config"), cache = home.resolve("c"))
    private val file = home.resolve("config/session.preferences_pb")
    private val token = stringPreferencesKey("token")

    /** False on Windows, where the file is written plainly. CI's Linux runs the checks of the permissions. */
    private val hasPosix = "posix" in home.fileSystem.supportedFileAttributeViews()

    @AfterTest
    @OptIn(ExperimentalPathApi::class)
    fun deleteHome() {
        home.deleteRecursively()
    }

    @Test
    fun `the session is still there when the app opens it again`() = runTest {
        withSession { it.edit { saved -> saved[token] = "secret" }.getOrThrow() }

        assertEquals(preferencesOf(token to "secret"), withSession { it.read().getOrThrow() })
    }

    @Test
    fun `every write leaves the file to its owner alone, or warns that it can't`() = runTest {
        val warnings = Warnings()
        Logger.addLogWriter(warnings)

        for ((index, value) in listOf("first", "second").withIndex()) {
            withSession { it.edit { saved -> saved[token] = value }.getOrThrow() }

            // Without POSIX permissions the warning shows that DataStore's write came through here.
            if (hasPosix) {
                assertEquals("rw-------", permissions(file))
            } else {
                assertEquals(index + 1, warnings.count { "session.preferences_pb" in it })
            }
        }
    }

    @Test
    fun `a file is closed to others before its first byte, even one that was open to them`() {
        val new = home.resolve("new")
        val old = home.resolve("old").apply { writeText("old") }
        if (hasPosix) Files.setPosixFilePermissions(old, PosixFilePermissions.fromString("rw-r--r--"))

        for (target in listOf(new, old)) {
            OwnerOnlyFileSystem().sink(target.toOkioPath()).buffer().use { sink ->
                if (hasPosix) assertEquals("rw-------", permissions(target))
                sink.writeUtf8("secret")
            }

            assertEquals("secret", target.readText())
        }
    }

    @Test
    fun `opening a file as DataStore does closes it to others too`() {
        val target = home.resolve("opened")

        OwnerOnlyFileSystem().openReadWrite(target.toOkioPath()).use { handle ->
            if (hasPosix) assertEquals("rw-------", permissions(target))
            handle.sink().buffer().use { it.writeUtf8("secret") }
        }

        assertEquals("secret", target.readText())
    }

    private fun permissions(path: Path): String = PosixFilePermissions.toString(Files.getPosixFilePermissions(path))

    private suspend fun <T> TestScope.withSession(block: suspend (SessionStore) -> T): T {
        val job = Job(parent = coroutineContext.job)
        val file = PlatformDataStoreBindings.platformSessionFile(appDirs)
        return try {
            block(openSessionStore(file, CoroutineScope(coroutineContext + job)))
        } finally {
            job.cancelAndJoin()
        }
    }
}

/** Keeps the warnings that are logged. The logger can't give a writer back, so it stays, and harms no other test. */
private class Warnings(private val messages: MutableList<String> = mutableListOf()) :
    LogWriter(),
    List<String> by messages {

    override fun log(severity: Severity, message: String, tag: String, throwable: Throwable?) {
        if (severity == Severity.Warn) messages += message
    }
}
