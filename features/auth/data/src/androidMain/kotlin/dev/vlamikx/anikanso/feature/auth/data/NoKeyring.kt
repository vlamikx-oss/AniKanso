// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.auth.data

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject

/** Android's session file is encrypted with a key in the Keystore, so the token stays in it (ADR-0069). */
@ContributesBinding(AppScope::class)
@Inject
internal class NoKeyring : Keyring {

    override val isExpected: Boolean = false

    override suspend fun unlock(): KeyringAnswer<Unit> = KeyringAnswer.Missing

    override suspend fun read(): KeyringAnswer<String?> = KeyringAnswer.Missing

    override suspend fun store(token: String): KeyringAnswer<Unit> = KeyringAnswer.Missing

    override suspend fun delete() = Unit
}
