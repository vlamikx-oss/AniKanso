// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.auth.data

import dev.vlamikx.anikanso.core.testing.InMemorySessionFile
import dev.vlamikx.anikanso.core.testing.TestStart
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.hours

/** The token store where no keyring answers. `./gradlew ciDesktopKeyring` runs it on an empty bus, and with none. */
class MissingSecretServiceTest {

    private val file = InMemorySessionFile()
    private val token = token(viewerId = 7, expiresAt = TestStart + 1.hours)

    @Test
    fun theTokenIsKeptInTheFileAndTheSessionSaysSo() = runTest {
        withTokenStore(file, keyring = keyring(debug = false)) { it.logIn(token).getOrThrow() }

        withTokenStore(file, keyring = keyring(debug = false)) { store ->
            assertEquals(token.value, store.current())
            assertTrue(store.keptWithoutKeyring.value)
        }
    }
}
