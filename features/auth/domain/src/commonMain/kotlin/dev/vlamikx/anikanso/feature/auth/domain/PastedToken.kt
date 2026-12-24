// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.auth.domain

/** The token in [paste], which is the token alone or the whole address of AniList's page, `…#access_token=…&…`. */
fun tokenIn(paste: String): String {
    val trimmed = paste.trim()
    if (TOKEN_PARAMETER !in trimmed) return trimmed
    return trimmed.substringAfter(TOKEN_PARAMETER).substringBefore('&')
}

private const val TOKEN_PARAMETER = "access_token="
