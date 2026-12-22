// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.auth.data

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.time.Instant

class TokenClaimsTest {

    private val expiry = Instant.fromEpochSeconds(1_800_000_000)

    @Test
    fun readsTheViewerAndTheExpiry() {
        val payloads = mapOf(
            "as AniList writes them" to
                """{"aud":"1","jti":"x","iat":1700000000,"exp":1800000000,"sub":"42","scopes":[]}""",
            "a numeric sub" to """{"exp":1800000000,"sub":42}""",
            "an exp with a fraction" to """{"exp":1800000000.25,"sub":"42"}""",
            "characters only URL-safe Base64 has" to """{"exp":1800000000,"sub":"42","x":"???>>>~~~"}""",
        )
        for ((name, payload) in payloads) {
            val jwt = jwt(payload)

            val token = assertNotNull(viewerTokenOf(jwt), name)

            assertEquals(listOf(jwt, 42, expiry), listOf(token.value, token.viewerId, token.expiresAt), name)
        }
    }

    @Test
    fun aTokenWithoutBothIsNotAniLists() {
        val tokens = mapOf(
            "no sub" to jwt("""{"exp":1800000000}"""),
            "no exp" to jwt("""{"sub":"42"}"""),
            "a sub that isn't an id" to jwt("""{"exp":1800000000,"sub":"kansou"}"""),
            "an exp that isn't a time" to jwt("""{"exp":"soon","sub":"42"}"""),
            "null claims" to jwt("""{"exp":null,"sub":null}"""),
            "claims that aren't values" to jwt("""{"exp":[1800000000],"sub":{"id":42}}"""),
            "a payload that isn't an object" to jwt("""["sub","exp"]"""),
            "a payload that isn't JSON" to jwt("sub=42&exp=1800000000"),
            "a payload that isn't Base64" to "header.{}.signature",
            "no signature" to jwt("""{"exp":1800000000,"sub":"42"}""").substringBeforeLast('.'),
            "not a JWT" to "42",
            "nothing" to "",
        )
        for ((name, token) in tokens) assertNull(viewerTokenOf(token), name)
    }
}
