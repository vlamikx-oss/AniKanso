// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.model

/**
 * The Charts that rank a whole [type]. The other kind, the seasonal chart, isn't here: there is one for each [Season].
 *
 * A Chart's name is in the links to it, `/chart/{chart}`, so renaming one breaks the links already shared.
 */
enum class Chart(
    val type: MediaType,
    /** How many titles it stops at, or null when it goes on to AniList's end. */
    val length: Int? = null,
) {
    /** What people on AniList are most active about now. */
    TRENDING_ANIME(MediaType.ANIME),
    TRENDING_MANGA(MediaType.MANGA),

    /** What is in the most Libraries. */
    POPULAR_ANIME(MediaType.ANIME),
    POPULAR_MANGA(MediaType.MANGA),

    /** The popular manga from South Korea. */
    POPULAR_MANHWA(MediaType.MANGA),

    /** The best scored. */
    TOP_100_ANIME(MediaType.ANIME, length = 100),
    TOP_100_MANGA(MediaType.MANGA, length = 100),
}
