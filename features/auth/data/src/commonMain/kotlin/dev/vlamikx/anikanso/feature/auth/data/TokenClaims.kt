// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.auth.data

import dev.vlamikx.anikanso.feature.auth.domain.ViewerToken
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.io.encoding.Base64
import kotlin.time.Instant

/**
 * Reads whose token [jwt] is (`sub`) and when it expires (`exp`, in Unix seconds). Null when it doesn't say both, as
 * every AniList token does. The signature isn't checked: only AniList can, and it does on every request.
 */
internal fun viewerTokenOf(jwt: String): ViewerToken? {
    val claims = jwt.split('.').takeIf { it.size == JWT_PARTS }?.let { claimsIn(payload = it[1]) } ?: return null
    val viewerId = claims.text("sub")?.toIntOrNull() ?: return null
    // JWT lets a time have a fraction.
    val expiresAt = claims.text("exp")?.toDoubleOrNull()?.takeIf { it.isFinite() } ?: return null
    return ViewerToken(jwt, viewerId, Instant.fromEpochSeconds(expiresAt.toLong()))
}

private fun claimsIn(payload: String): JsonObject? = try {
    Json.parseToJsonElement(PayloadEncoding.decode(payload).decodeToString()) as? JsonObject
} catch (_: SerializationException) {
    null
} catch (_: IllegalArgumentException) {
    // It isn't Base64.
    null
}

/** The claim [name], whether the JSON has it as a string or as a number. */
private fun JsonObject.text(name: String): String? = (this[name] as? JsonPrimitive)?.content

/** A JWT leaves the padding out (RFC 7515, §2). */
private val PayloadEncoding = Base64.UrlSafe.withPadding(Base64.PaddingOption.ABSENT_OPTIONAL)

/** Header, payload and signature. */
private const val JWT_PARTS = 3
