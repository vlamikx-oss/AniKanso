// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.auth.data

/**
 * The place the desktop environment keeps secrets in, which holds one token of this app (ADR-0069). It may be locked, and
 * then it asks the user for its password. Every function but [delete] waits for that.
 */
internal interface Keyring {

    /** Whether tokens belong in a keyring on this platform. Android has none: it encrypts the session file. */
    val isExpected: Boolean

    /** Opens the keyring, and does nothing else. */
    suspend fun unlock(): KeyringAnswer<Unit>

    /** The token in the keyring, or null when it holds none. It never asks the user to create a keyring. */
    suspend fun read(): KeyringAnswer<String?>

    /** Puts [token] in the keyring, in place of any earlier one. */
    suspend fun store(token: String): KeyringAnswer<Unit>

    /** Deletes the token. It never asks the user anything, so a locked keyring keeps it. */
    suspend fun delete()
}

/** What came of asking the [Keyring] for something. */
internal sealed interface KeyringAnswer<out T> {

    /** The keyring is open, and did what it was asked. */
    class Opened<T>(val value: T) : KeyringAnswer<T>

    /** The keyring is there and didn't do it: the user dismissed its prompt, say. Another try may succeed. */
    data object Locked : KeyringAnswer<Nothing>

    /** This computer has no keyring, or nothing to reach one through. */
    data object Missing : KeyringAnswer<Nothing>
}
