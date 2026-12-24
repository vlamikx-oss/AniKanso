// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.auth.data

import androidx.datastore.preferences.core.preferencesOf
import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.model.SessionState
import dev.vlamikx.anikanso.core.testing.InMemorySessionFile
import dev.vlamikx.anikanso.core.testing.TestStart
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import org.purejava.secret.api.Collection
import org.purejava.secret.api.Service
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.hours

/**
 * The token store on a real keyring that is locked. `./gradlew ciDesktopKeyring` starts one for this class alone, since
 * nothing there can show the prompt that would open it again. That counts as a user who dismisses it.
 */
@OptIn(ExperimentalCoroutinesApi::class) // The virtual time.
class LockedSecretServiceTest {

    private val first = token(viewerId = 7, expiresAt = TestStart + 1.hours)
    private val second = token(viewerId = 7, expiresAt = TestStart + 1.hours, login = "second")

    @Test
    fun aKeyringNobodyOpensLapsesTheSessionAndTakesNoLogin() = runTest {
        val file = InMemorySessionFile()
        withTokenStore(file, keyring = keyring(debug = false)) { it.logIn(first).getOrThrow() }
        val default = Service().readAlias("default").succeeded()
        Service().lock(listOf(default)).succeeded()
        assertEquals(true, Collection(default).isLocked.succeeded())

        withTokenStore(file, keyring = keyring(debug = false)) { store ->
            assertNull(store.current())
            assertEquals(SessionState.Lapsed(7), store.state.value)
            assertTrue(
                currentTime >= KeyringPromptGate.WINDOW_LIMIT.inWholeMilliseconds,
                "the prompt waited for a window",
            )
        }

        val newFile = InMemorySessionFile()
        withTokenStore(newFile, keyring = keyring(debug = false)) { store ->
            assertIs<AppError.KeyringLocked>(store.logIn(second).exceptionOrNull())
        }
        assertEquals(preferencesOf(), newFile.withStore { it.read().getOrThrow() }, "the file has no token either")
    }
}
