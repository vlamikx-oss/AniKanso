// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.auth.data

import dev.vlamikx.anikanso.core.testing.InMemorySessionFile
import dev.vlamikx.anikanso.core.testing.TestStart
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.freedesktop.dbus.DBusPath
import org.purejava.secret.api.Item
import org.purejava.secret.api.Service
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.hours

/**
 * The token store on a real keyring, which `./gradlew ciDesktopKeyring` starts, unlocked and empty.
 */
class SecretServiceKeyringTest {

    private val file = InMemorySessionFile()
    private val first = token(viewerId = 7, expiresAt = TestStart + 1.hours)
    private val second = token(viewerId = 7, expiresAt = TestStart + 1.hours, login = "second")

    @BeforeTest
    fun emptyTheKeyring() = runTest {
        for (debug in listOf(true, false)) keyring(debug).delete()
    }

    private suspend fun <T> TestScope.start(debug: Boolean = false, block: suspend (TokenStore) -> T): T =
        withTokenStore(file, keyring = keyring(debug), block = block)

    @Test
    fun aTokenIsStoredReadReplacedAndDeleted() = runTest {
        start { store ->
            store.logIn(first).getOrThrow()
            assertFalse(store.keptWithoutKeyring.value)
        }
        assertEquals(first.value, start { it.current() }, "read after a restart")

        start { it.logIn(second).getOrThrow() }
        assertEquals(second.value, start { it.current() }, "replaced")
        assertEquals(listOf("AniKanso – AniList login"), labels("dev.vlamikx.anikanso"), "one item")

        start { it.reportRefused(second.value) }
        assertEquals(emptyList(), labels("dev.vlamikx.anikanso"), "deleted")
        assertNull(start { it.current() })
    }

    @Test
    fun aDebugRunHasAnItemOfItsOwn() = runTest {
        val debugFile = InMemorySessionFile()
        start { it.logIn(first).getOrThrow() }
        withTokenStore(debugFile, keyring = keyring(debug = true)) { it.logIn(second).getOrThrow() }

        assertEquals(listOf("AniKanso debug – AniList login"), labels("dev.vlamikx.anikanso.debug"))
        assertEquals(first.value, start { it.current() })

        withTokenStore(debugFile, keyring = keyring(debug = true)) { it.reportRefused(second.value) }
        assertEquals(first.value, start { it.current() }, "after the debug run's was deleted")
    }

    /** What the items of the app on the bus as [application] are called. */
    private fun labels(application: String): List<String> = Service().searchItems(mapOf("application" to application))
        .succeeded()
        .let { it.a + it.b }
        .map { path: DBusPath -> Item(path).label.succeeded() }
}
