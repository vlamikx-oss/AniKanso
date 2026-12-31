// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.media.data

import dev.vlamikx.anikanso.core.network.graphql.animethemes.type.ResourceSite
import dev.vlamikx.anikanso.core.network.graphql.animethemes.type.ThemeType
import dev.vlamikx.anikanso.feature.media.data.graphql.animethemes.ThemeSongsQuery

/**
 * The openings and then the endings of the anime that AniList knows as [mediaId], each by number. One that is there twice,
 * as with an English dub, counts once. The insert songs aren't Theme songs.
 */
internal fun ThemeSongsQuery.Data.toThemeSongs(mediaId: Int): StoredThemeSongs {
    val themes = filterAnimeByExternalSite
        .filter { anime -> anime.resourcesV2.any { it.site == ResourceSite.ANILIST && it.externalId == mediaId } }
        .flatMap { anime -> anime.themes.map { anime to it } }
    val songs = listOf(ThemeType.OP, ThemeType.ED).flatMap { type ->
        themes.filter { (_, theme) -> theme.type == type }
            .sortedBy { (_, theme) -> theme.number }
            .distinctBy { (_, theme) -> theme.number to theme.title }
    }
    return StoredThemeSongs(songs.map { (anime, theme) -> theme.toStored(anime.siteUrl) })
}

/** The only opening or ending has no number. */
private val ThemeSongsQuery.Theme.number: Int get() = sequence ?: 1

private val ThemeSongsQuery.Theme.title: String?
    get() = song?.title?.run { romaji?.ifBlank { null } ?: native?.ifBlank { null } }

private fun ThemeSongsQuery.Theme.toStored(animeUrl: String) = StoredThemeSong(
    slug = slug,
    title = title,
    performers = song?.staff.orEmpty()
        .filter { it.role == PERFORMANCE }
        .map { StoredPerformer(it.artist.name.main, it.`as`) }
        .distinctBy { it.name },
    entries = entries.map { StoredThemeEntry(it.version, it.episodes, isSpoiler = it.spoiler, isNsfw = it.nsfw) },
    url = pageOf(animeUrl),
)

/**
 * The page of the first video, such as `…/anime/bleach/OP1-DVD528`. As the site names them, a later version comes after the
 * slug, and tags only where the video has some: `…/OP1v2`. A name without its video is a page that doesn't exist, so
 * without any video it is the page of the anime.
 */
private fun ThemeSongsQuery.Theme.pageOf(animeUrl: String): String {
    val (entry, video) = entries.firstNotNullOfOrNull { entry -> entry.videos.nodes.firstOrNull()?.let { entry to it } }
        ?: return animeUrl
    val version = if (entry.version > 1) "v${entry.version}" else ""
    val tags = if (video.tags.isEmpty()) "" else "-${video.tags}"
    return "$animeUrl/$slug$version$tags"
}

/** What AnimeThemes.moe calls the role of whoever performs a song, among those who wrote and arranged it. */
private const val PERFORMANCE = "Performance"
