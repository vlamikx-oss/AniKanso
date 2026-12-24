// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.auth.data

import kotlinx.coroutines.CompletableDeferred

/** A keyring in memory, which outlives each start of the app as the desktop's does. */
internal class FakeKeyring(var condition: Condition = Condition.Open) : Keyring {

    enum class Condition { Open, Locked, Missing }

    /** The token it holds. */
    var token: String? = null

    /** While set, the prompt is on the screen and the user hasn't answered it. */
    var prompt: CompletableDeferred<Unit>? = null

    override val isExpected: Boolean = true

    override suspend fun unlock(): KeyringAnswer<Unit> = whenOpen { }

    override suspend fun read(): KeyringAnswer<String?> = whenOpen { token }

    override suspend fun store(token: String): KeyringAnswer<Unit> = whenOpen { this.token = token }

    override suspend fun delete() {
        if (condition == Condition.Open) token = null
    }

    private suspend fun <T> whenOpen(block: () -> T): KeyringAnswer<T> {
        prompt?.await()
        return when (condition) {
            Condition.Open -> KeyringAnswer.Opened(block())
            Condition.Locked -> KeyringAnswer.Locked
            Condition.Missing -> KeyringAnswer.Missing
        }
    }
}

/** Android's, which has none. */
internal object NoKeyringExpected : Keyring {
    override val isExpected: Boolean = false
    override suspend fun unlock(): KeyringAnswer<Unit> = KeyringAnswer.Missing
    override suspend fun read(): KeyringAnswer<String?> = KeyringAnswer.Missing
    override suspend fun store(token: String): KeyringAnswer<Unit> = KeyringAnswer.Missing
    override suspend fun delete() = Unit
}
