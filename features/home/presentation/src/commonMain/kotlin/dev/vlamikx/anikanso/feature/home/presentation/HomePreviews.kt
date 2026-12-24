// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.home.presentation

import androidx.compose.runtime.Composable
import dev.vlamikx.anikanso.core.designsystem.preview.AniKansoPreview
import dev.vlamikx.anikanso.core.designsystem.preview.FormFactorPreviews
import dev.vlamikx.anikanso.core.model.AiringEpisode
import dev.vlamikx.anikanso.core.model.ListLayout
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
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.datetime.LocalDateTime
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

@FormFactorPreviews
@Composable
internal fun HomeGuestPreview() = HomePreview(HomeState.Guest)

@FormFactorPreviews
@Composable
internal fun HomeContinuePreview() = HomePreview(PreviewPage)

@FormFactorPreviews
@Composable
internal fun HomeCompactPreview() = HomePreview(PreviewPage.copy(layout = ListLayout.Compact))

/** One row has been completed and one is Caught up. Both keep their places, while the changes wait to sync. */
@FormFactorPreviews
@Composable
internal fun HomeHeldRowsPreview() = HomePreview(
    PreviewPage.copy(
        waitingChanges = 2,
        content = HomeContent.Loaded(
            PreviewItems.map { item ->
                when (item.media.title.romaji) {
                    "Clockwork Orchard" -> item.copy(progress = 1224)

                    "Snow on the Signal Tower" ->
                        item.copy(status = MediaListStatus.COMPLETED, progress = 25, showStatus = true)

                    else -> item
                }
            }.toImmutableList(),
        ),
    ),
)

@FormFactorPreviews
@Composable
internal fun HomeLoadingPreview() = HomePreview(PreviewPage.copy(content = HomeContent.Loading))

@FormFactorPreviews
@Composable
internal fun HomeFailedPreview() = HomePreview(PreviewPage.copy(content = HomeContent.Failed(canRetry = true)))

@FormFactorPreviews
@Composable
internal fun HomeEmptyPreview() = HomePreview(PreviewPage.copy(content = HomeContent.Empty))

@FormFactorPreviews
@Composable
internal fun HomeCaughtUpPreview() = HomePreview(
    PreviewPage.copy(
        content = HomeContent.CaughtUp(
            NextEpisode(
                title = PREVIEW_NEXT_TITLE,
                episode = 6,
                airingAt = PreviewNow + 30.minutes,
                inWeek = LocalDateTime.parse("2026-01-15T18:30"),
            ),
        ),
    ),
)

@FormFactorPreviews
@Composable
internal fun HomeLapsedPreview() = HomePreview(PreviewPage.copy(lapsed = true))

@Composable
private fun HomePreview(state: HomeState) {
    AniKansoPreview { HomeScreen(state = state, onEvent = {}) }
}

private const val PREVIEW_NEXT_TITLE = "Harbour Lights"

private val PreviewNow = Instant.parse("2026-01-15T18:00:00Z")

private val PreviewItems = persistentListOf(
    previewItem("The Last Ferry", progress = 0, score = 0, episodes = null),
    previewItem("Clockwork Orchard", progress = 1223, score = 90, episodes = null, next = 1225 to 6.days + 18.hours),
    previewItem("The Lantern Keeper’s Apprentice", progress = 7, score = 65, episodes = 12, next = 11 to 47.minutes),
    previewItem("Snow on the Signal Tower", progress = 24, score = 0, episodes = 25),
    previewItem("A Year of Small Doors", progress = 3, score = 80, episodes = 12)
        .copy(status = MediaListStatus.REPEATING),
    previewItem("Paper Boats", progress = 34, score = 75, chapters = 120, format = MediaFormat.MANGA),
    previewItem(
        "I Was Reborn as the Weather Forecast and Now Everyone Plans Their Picnics Around Me",
        progress = 112,
        score = 0,
        format = MediaFormat.NOVEL,
    ),
)

private val PreviewPage = HomeState.Viewer(now = PreviewNow, content = HomeContent.Loaded(PreviewItems))

/** An entry in progress. An anime with a [next] episode, after some time, is airing. */
private fun previewItem(
    title: String,
    progress: Int,
    score: Int,
    episodes: Int? = null,
    chapters: Int? = null,
    format: MediaFormat = MediaFormat.TV,
    next: Pair<Int, Duration>? = null,
): LibraryItem {
    val media = MediaCard(
        id = title.hashCode(),
        type = if (format == MediaFormat.TV) MediaType.ANIME else MediaType.MANGA,
        format = format,
        status = if (next != null) MediaStatus.RELEASING else MediaStatus.FINISHED,
        isAdult = false,
        title = MediaTitle(romaji = title, english = null, native = null),
        // Never loaded: a preview has no network, and the screenshot test draws a picture of its own instead.
        cover = MediaCover("https://example.com/cover.png", large = null, extraLarge = null, color = "#1a78bb"),
        episodes = episodes,
        chapters = chapters,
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
