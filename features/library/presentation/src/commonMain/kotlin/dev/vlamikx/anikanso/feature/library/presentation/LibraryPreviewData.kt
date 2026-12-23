// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.presentation

import dev.vlamikx.anikanso.core.model.AiringEpisode
import dev.vlamikx.anikanso.core.model.MediaCard
import dev.vlamikx.anikanso.core.model.MediaCover
import dev.vlamikx.anikanso.core.model.MediaFormat
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.MediaStatus
import dev.vlamikx.anikanso.core.model.MediaTitle
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.ScoreFormat
import dev.vlamikx.anikanso.core.model.airedEpisodes
import dev.vlamikx.anikanso.core.ui.media.LibraryItem
import dev.vlamikx.anikanso.feature.library.domain.LibraryTab
import dev.vlamikx.anikanso.feature.library.domain.TabCount
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

internal const val PREVIEW_LIST = "Rainy evenings"

private val PreviewNow = Instant.parse("2026-01-15T18:00:00Z")

internal val PreviewItems = listOf(
    previewItem("Harbour Lights", progress = 1180, score = 85, episodes = null, next = 1181 to 14.days + 23.hours),
    previewItem("The Last Ferry", progress = 0, score = 0, episodes = null),
    previewItem(
        "I Was Reborn as the Weather Forecast and Now Everyone Plans Their Picnics Around Me",
        progress = 25,
        score = 70,
        episodes = 26,
        next = 26 to 5.days,
    ),
    previewItem("Clockwork Orchard", progress = 1223, score = 90, episodes = null, next = 1225 to 6.days + 18.hours),
    previewItem("The Lantern Keeper’s Apprentice", progress = 7, score = 65, episodes = 12, next = 11 to 3.hours),
    previewItem("Snow on the Signal Tower", progress = 17, score = 0, episodes = 25),
    previewItem("A Year of Small Doors", progress = 3, score = 80, episodes = 12),
)

internal val PreviewWatching = LibraryContent.Loaded(
    tabs = persistentListOf(
        TabCount(LibraryTab.Status(MediaListStatus.CURRENT), 11),
        TabCount(LibraryTab.Status(MediaListStatus.REPEATING), 1),
        TabCount(LibraryTab.Status(MediaListStatus.PLANNING), 4),
        TabCount(LibraryTab.Status(MediaListStatus.COMPLETED), 128),
        TabCount(LibraryTab.Status(MediaListStatus.PAUSED), 2),
        TabCount(LibraryTab.Status(MediaListStatus.DROPPED), 3),
        TabCount(LibraryTab.CustomList(PREVIEW_LIST), 7),
    ),
    selected = LibraryTab.Status(MediaListStatus.CURRENT),
    items = PreviewItems.toImmutableList(),
)

internal val PreviewEmptyTab = LibraryContent.Loaded(
    tabs = persistentListOf(
        TabCount(LibraryTab.Status(MediaListStatus.CURRENT), 0),
        TabCount(LibraryTab.Status(MediaListStatus.PLANNING), 4),
    ),
    selected = LibraryTab.Status(MediaListStatus.CURRENT),
    items = persistentListOf(),
)

internal val PreviewPage = LibraryState.Viewer(now = PreviewNow, type = MediaType.ANIME, content = PreviewWatching)

/** An anime being watched, which airs while it has a [next] episode, after some time. */
private fun previewItem(
    title: String,
    progress: Int,
    score: Int,
    episodes: Int?,
    next: Pair<Int, Duration>? = null,
): LibraryItem {
    val media = MediaCard(
        id = title.hashCode(),
        type = MediaType.ANIME,
        format = MediaFormat.TV,
        status = if (next != null) MediaStatus.RELEASING else MediaStatus.FINISHED,
        isAdult = false,
        title = MediaTitle(romaji = title, english = null, native = null),
        // Never loaded: a preview has no network, and the screenshot test draws a picture of its own instead.
        cover = MediaCover(
            medium = "https://example.com/cover.png",
            large = null,
            extraLarge = null,
            color = "#1a78bb",
        ),
        episodes = episodes,
        chapters = null,
        volumes = null,
        startYear = null,
        weightedScore = null,
        genres = emptyList(),
        nextAiringEpisode = next?.let { (episode, inTime) -> AiringEpisode(episode, PreviewNow + inTime) },
    )
    return LibraryItem(
        media = media,
        status = MediaListStatus.CURRENT,
        progress = progress,
        scoreRaw = score,
        scoreFormat = ScoreFormat.POINT_10_DECIMAL,
        titleLanguage = null,
        airedEpisodes = media.airedEpisodes(newestAired = null),
    )
}
