// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.datastore

import androidx.datastore.core.FileStorage
import androidx.datastore.preferences.core.PreferencesFileSerializer
import androidx.datastore.tink.AeadSerializer
import com.google.crypto.tink.Aead
import com.google.crypto.tink.integration.android.AndroidKeystore
import java.io.File
import java.security.GeneralSecurityException
import java.security.ProviderException

/** The session in [file], encrypted with [aead]. */
internal fun encryptedSessionFile(file: File, aead: Aead): SessionFile = SessionFile(
    FileStorage(
        AeadSerializer(
            aead = aead,
            wrappedSerializer = PreferencesFileSerializer,
            associatedData = SESSION_FILE_NAME.encodeToByteArray(),
        ),
    ) { file },
)

/**
 * Encrypts with the AES-256-GCM key [alias] in the Android Keystore, which no app can read, this one included. The
 * first [encrypt] makes the key, and it is kept after that, even when the file it encrypted is gone.
 *
 * The Keystore is a service of its own and fails now and then, so everything is tried twice. Every failure is a
 * [GeneralSecurityException], which DataStore takes for an unreadable file.
 */
internal class KeystoreAead(private val alias: String) : Aead {

    override fun encrypt(plaintext: ByteArray, associatedData: ByteArray): ByteArray = triedTwice {
        if (!AndroidKeystore.hasKey(alias)) AndroidKeystore.generateNewAes256GcmKey(alias)
        AndroidKeystore.getAead(alias).encrypt(plaintext, associatedData)
    }

    override fun decrypt(ciphertext: ByteArray, associatedData: ByteArray): ByteArray = triedTwice {
        AndroidKeystore.getAead(alias).decrypt(ciphertext, associatedData)
    }

    // Tink's `AndroidKeystore` isn't thread-safe.
    @Synchronized
    private fun triedTwice(block: () -> ByteArray): ByteArray = try {
        block()
    } catch (_: GeneralSecurityException) {
        lastTry(block)
    } catch (_: ProviderException) {
        lastTry(block)
    }

    private fun lastTry(block: () -> ByteArray): ByteArray {
        Thread.sleep(KEYSTORE_RETRY_MILLIS)
        return try {
            block()
        } catch (e: ProviderException) {
            throw GeneralSecurityException(e)
        }
    }
}

/** The name of the key in the Keystore. Another name would make every saved login unreadable. */
internal const val SESSION_KEY_ALIAS = "anikanso_session"

private const val KEYSTORE_RETRY_MILLIS = 50L
