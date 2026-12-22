// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.datastore

import androidx.datastore.core.FileStorage
import androidx.datastore.core.Serializer
import androidx.datastore.preferences.core.PreferencesFileSerializer
import androidx.datastore.tink.AeadSerializer
import com.google.crypto.tink.Aead
import com.google.crypto.tink.integration.android.AndroidKeystore
import kotlinx.coroutines.delay
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.security.GeneralSecurityException
import java.security.ProviderException
import kotlin.time.Duration.Companion.milliseconds

/** The session in [file], encrypted with [aead]. */
internal fun encryptedSessionFile(file: File, aead: Aead): SessionFile = SessionFile(
    FileStorage(
        TriedTwice(
            AeadSerializer(
                aead = aead,
                wrappedSerializer = PreferencesFileSerializer,
                associatedData = SESSION_FILE_NAME.encodeToByteArray(),
            ),
        ),
    ) { file },
)

/**
 * Encrypts with the AES-256-GCM key [alias] in the Android Keystore, which never gives the key out, not even to this
 * app. The first [encrypt] makes the key, and it is kept after that, even when the file it encrypted is gone.
 *
 * Every failure is a [GeneralSecurityException], as [Aead] asks. The Keystore's own are unchecked.
 */
internal class KeystoreAead(private val alias: String) : Aead {

    override fun encrypt(plaintext: ByteArray, associatedData: ByteArray): ByteArray = inKeystore {
        if (!AndroidKeystore.hasKey(alias)) AndroidKeystore.generateNewAes256GcmKey(alias)
        AndroidKeystore.getAead(alias).encrypt(plaintext, associatedData)
    }

    override fun decrypt(ciphertext: ByteArray, associatedData: ByteArray): ByteArray = inKeystore {
        AndroidKeystore.getAead(alias).decrypt(ciphertext, associatedData)
    }

    // Tink's `AndroidKeystore` isn't thread-safe.
    @Synchronized
    private fun inKeystore(block: () -> ByteArray): ByteArray = try {
        block()
    } catch (e: ProviderException) {
        throw GeneralSecurityException(e)
    }
}

/**
 * Tries [once] a second time when it fails. The Keystore is a service of its own and can fail for a moment, and without
 * this DataStore would take that for an unreadable file and replace it, which logs the Viewer out.
 */
private class TriedTwice<T>(private val once: Serializer<T>) : Serializer<T> by once {

    override suspend fun readFrom(input: InputStream): T {
        val content = input.readBytes()
        return twice { once.readFrom(content.inputStream()) }
    }

    // `AeadSerializer` writes only once it has encrypted, so a failed try leaves nothing in the file.
    override suspend fun writeTo(t: T, output: OutputStream) = twice { once.writeTo(t, output) }

    private suspend fun <R> twice(block: suspend () -> R): R = try {
        block()
    } catch (_: GeneralSecurityException) {
        delay(KeystoreRetryDelay)
        block()
    } catch (_: IOException) {
        delay(KeystoreRetryDelay)
        block()
    }
}

/** The name of the key in the Keystore. Another name would make every saved login unreadable. */
internal const val SESSION_KEY_ALIAS = "anikanso_session"

private val KeystoreRetryDelay = 100.milliseconds
