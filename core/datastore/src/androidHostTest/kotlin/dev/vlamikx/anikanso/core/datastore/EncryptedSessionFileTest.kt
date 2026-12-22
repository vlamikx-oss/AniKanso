// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.datastore

import android.os.Build
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.preferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import com.google.crypto.tink.Aead
import com.google.crypto.tink.subtle.AesGcmJce
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.job
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.security.GeneralSecurityException
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse

/**
 * The encrypted file with keys of its own: a test on the host has no Android Keystore. Robolectric gives DataStore
 * the Android version by which it picks how to replace a file: before API 26 that fails on Windows.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [Build.VERSION_CODES.S]) // The app's minSdk.
class EncryptedSessionFileTest {

    private val folder: File = createTempDirectory("anikanso-session").toFile()
    private val file = folder.resolve(SESSION_FILE_NAME)
    private val token = stringPreferencesKey("token")

    @AfterTest
    fun deleteFolder() {
        folder.deleteRecursively()
    }

    @Test
    fun `the file doesn't show what is in it, and the same key reads it back`() = runTest {
        val key = key(1)
        withSession(key) { it.edit { saved -> saved[token] = "secret" }.getOrThrow() }

        assertFalse("secret" in file.readBytes().decodeToString())
        assertEquals(preferencesOf(token to "secret"), withSession(key) { it.read().getOrThrow() })
    }

    @Test
    fun `the content is tied to the file's name`() = runTest {
        val key = key(1)
        withSession(key) { it.edit { saved -> saved[token] = "secret" }.getOrThrow() }

        // Decrypting throws when the associated data is another.
        val content = key.decrypt(file.readBytes(), "session.preferences_pb".encodeToByteArray())

        assertContentEquals("secret".encodeToByteArray(), content.takeLast("secret".length).toByteArray())
    }

    @Test
    fun `a file of a lost key becomes an empty one that can be written again`() = runTest {
        withSession(key(1)) { it.edit { saved -> saved[token] = "secret" }.getOrThrow() }

        assertEquals(emptyPreferences(), withSession(key(2)) { it.read().getOrThrow() })

        withSession(key(2)) { it.edit { saved -> saved[token] = "newer" }.getOrThrow() }
        assertEquals(preferencesOf(token to "newer"), withSession(key(2)) { it.read().getOrThrow() })
    }

    @Test
    fun `a Keystore that fails for a moment costs neither the write nor the login`() = runTest {
        val flaky = FailsEveryFirstTry(key(1))
        withSession(flaky) { it.edit { saved -> saved[token] = "secret" }.getOrThrow() }

        assertEquals(preferencesOf(token to "secret"), withSession(flaky) { it.read().getOrThrow() })
    }

    private fun key(seed: Byte): Aead = AesGcmJce(ByteArray(size = 32) { seed })

    private suspend fun <T> TestScope.withSession(aead: Aead, block: suspend (SessionStore) -> T): T {
        val job = Job(parent = coroutineContext.job)
        return try {
            block(openSessionStore(encryptedSessionFile(file, aead), CoroutineScope(coroutineContext + job)))
        } finally {
            job.cancelAndJoin()
        }
    }
}

/** Fails the first of every two calls, as a busy Android Keystore does. */
private class FailsEveryFirstTry(private val aead: Aead) : Aead {
    private var calls = 0

    override fun encrypt(plaintext: ByteArray, associatedData: ByteArray): ByteArray {
        failFirst()
        return aead.encrypt(plaintext, associatedData)
    }

    override fun decrypt(ciphertext: ByteArray, associatedData: ByteArray): ByteArray {
        failFirst()
        return aead.decrypt(ciphertext, associatedData)
    }

    private fun failFirst() {
        if (calls++ % 2 == 0) throw GeneralSecurityException("The Keystore is busy.")
    }
}
