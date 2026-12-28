// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.app.shared

import androidx.navigation3.runtime.NavKey
import dev.vlamikx.anikanso.core.navigation.DeepLinkCodec

/**
 * Which of AniList's pages the app has too: the first segment of a page's path there, and of ours. Android's manifest
 * claims the same ones.
 */
private val Rewrites = mapOf(
    "anime" to "media",
    "manga" to "media",
    "character" to "character",
    "staff" to "staff",
    "studio" to "studio",
)

/** A page's kind and id. A slug, a page below it, a query and a fragment may follow, which our paths don't have. */
private val AniListPage = Regex("""https?://(?:www\.)?anilist\.co/([a-z]+)/([0-9]+)(?:[/?#].*)?""")

/**
 * Our own path to what the AniList page [url] is about, for a [DeepLinkCodec] to read, or null when the app has no such
 * page (ADR-0067): `https://anilist.co/anime/21/One-Piece/characters` becomes `/media/21`.
 */
internal fun aniListPath(url: String): String? {
    val (kind, id) = AniListPage.matchEntire(url)?.destructured ?: return null
    return Rewrites[kind]?.let { "/$it/$id" }
}

/** The screen that shows what the AniList page [url] is about, or null when there is none. */
internal fun DeepLinkCodec.decodeAniListLink(url: String): NavKey? = aniListPath(url)?.let(::decode)
