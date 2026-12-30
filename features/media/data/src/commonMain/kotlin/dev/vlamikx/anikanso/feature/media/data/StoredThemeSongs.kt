// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.media.data

import dev.vlamikx.anikanso.feature.media.domain.ThemeSong
import dev.vlamikx.anikanso.feature.media.domain.mergedEpisodes
import kotlinx.serialization.Serializable

/** The Theme songs of an anime, in the order the page shows them, as the database keeps them. */
@Serializable
internal data class StoredThemeSongs(val songs: List<StoredThemeSong> = emptyList())

/** An opening or an ending. The [slug] is what AnimeThemes.moe calls it, such as "OP1", and [url] is its page there. */
@Serializable
internal data class StoredThemeSong(
    val slug: String,
    val title: String?,
    val performers: List<StoredPerformer>,
    val entries: List<StoredThemeEntry>,
    val url: String,
)

/** Who performs the song, and [as] which character, if as one. */
@Serializable
internal data class StoredPerformer(val name: String, val `as`: String? = null)

/** One version of the opening or ending, and the [episodes] it plays in, as people wrote them: "1-12, 14". */
@Serializable
internal data class StoredThemeEntry(
    val version: Int,
    val episodes: String?,
    val isSpoiler: Boolean,
    val isNsfw: Boolean,
)

internal fun StoredThemeSongs.toThemeSongs(): List<ThemeSong> = songs.map { song ->
    ThemeSong(
        slug = song.slug,
        title = song.title,
        performers = song.performers.map { it.name },
        episodes = mergedEpisodes(song.entries.mapNotNull { it.episodes }),
        isSpoiler = song.entries.any { it.isSpoiler },
        url = song.url,
    )
}
