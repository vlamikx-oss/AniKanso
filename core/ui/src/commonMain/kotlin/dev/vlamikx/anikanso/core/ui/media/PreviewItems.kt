// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.ui.media

import dev.vlamikx.anikanso.core.model.AiringEpisode
import dev.vlamikx.anikanso.core.model.MediaCard
import dev.vlamikx.anikanso.core.model.MediaCover
import dev.vlamikx.anikanso.core.model.MediaFormat
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.MediaStatus
import dev.vlamikx.anikanso.core.model.MediaTitle
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.ScoreFormat
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

/** When the previews are looked at, which their countdowns count from. */
internal val PreviewNow = Instant.parse("2026-01-15T18:00:00Z")

/** One entry per thing a row can show, on invented titles, with every Score format among them. */
internal val PreviewItems = listOf(
    // Airing, with a countdown and new episodes.
    LibraryItem(
        media = previewMedia(
            "The Lantern Keeper’s Apprentice",
            MediaStatus.RELEASING,
            episodes = 12,
            next = airing(10, 52.hours),
        ),
        status = MediaListStatus.CURRENT,
        progress = 7,
        scoreRaw = 85,
        scoreFormat = ScoreFormat.POINT_10_DECIMAL,
        titleLanguage = null,
        airedEpisodes = 9,
    ),
    // Caught up with an airing anime, so +1 is disabled.
    LibraryItem(
        media = previewMedia(
            "Harbour Lights",
            MediaStatus.RELEASING,
            episodes = null,
            next = airing(
                1181,
                3.hours + 20.minutes,
            ),
        ),
        status = MediaListStatus.CURRENT,
        progress = 1180,
        scoreRaw = 73,
        scoreFormat = ScoreFormat.POINT_100,
        titleLanguage = null,
        airedEpisodes = 1180,
    ),
    // Rereading a manga.
    LibraryItem(
        media = previewMedia("Paper Boats", MediaStatus.FINISHED, MediaFormat.MANGA, chapters = 120),
        status = MediaListStatus.REPEATING,
        progress = 34,
        scoreRaw = 60,
        scoreFormat = ScoreFormat.POINT_5,
        titleLanguage = null,
    ),
    // An adult title, with a Smileys score and its status.
    LibraryItem(
        media = previewMedia("Midnight Greenhouse", MediaStatus.FINISHED, MediaFormat.OVA, 2, isAdult = true),
        status = MediaListStatus.COMPLETED,
        progress = 2,
        scoreRaw = 85,
        scoreFormat = ScoreFormat.POINT_3,
        titleLanguage = null,
        showStatus = true,
    ),
    // Unscored, with no known total and a title too long for its line.
    LibraryItem(
        media = previewMedia(
            "I Was Reborn as the Weather Forecast and Now Everyone Plans Their Picnics Around Me",
            MediaStatus.RELEASING,
            MediaFormat.NOVEL,
        ),
        status = MediaListStatus.CURRENT,
        progress = 34,
        scoreRaw = 0,
        scoreFormat = ScoreFormat.POINT_10,
        titleLanguage = null,
    ),
    LibraryItem(
        media = previewMedia("Clockwork Orchard", MediaStatus.FINISHED, episodes = 24),
        status = MediaListStatus.PAUSED,
        progress = 6,
        scoreRaw = 80,
        scoreFormat = ScoreFormat.POINT_10,
        titleLanguage = null,
        showStatus = true,
    ),
)

/** The titles of [PreviewItems] with the facts of a catalogue's card, but for the last, which has only a title. */
internal val PreviewCatalogue = PreviewItems.mapIndexed { index, item ->
    if (index == PreviewItems.lastIndex) {
        item.media.copy(format = null, episodes = null)
    } else {
        item.media.copy(
            startYear = 2026 - index,
            weightedScore = (91 - index).takeIf { index != 1 },
            genres = listOf("Adventure", "Slice of Life", "Supernatural", "Drama").drop(index % 2),
        )
    }
}

private fun previewMedia(
    title: String,
    status: MediaStatus,
    format: MediaFormat = MediaFormat.TV,
    episodes: Int? = null,
    chapters: Int? = null,
    next: AiringEpisode? = null,
    isAdult: Boolean = false,
) = MediaCard(
    id = title.hashCode(),
    type = if (format == MediaFormat.MANGA || format == MediaFormat.NOVEL) MediaType.MANGA else MediaType.ANIME,
    format = format,
    status = status,
    isAdult = isAdult,
    title = MediaTitle(romaji = title, english = null, native = null),
    // Never loaded: a preview has no network, and the screenshot test draws a picture of its own instead.
    cover = MediaCover(
        medium = "https://example.com/cover.png",
        large = null,
        extraLarge = null,
        color = "#1a78bb",
    ),
    episodes = episodes,
    chapters = chapters,
    volumes = null,
    startYear = null,
    weightedScore = null,
    genres = emptyList(),
    nextAiringEpisode = next,
)

private fun airing(episode: Int, inTime: Duration) = AiringEpisode(episode, airingAt = PreviewNow + inTime)
