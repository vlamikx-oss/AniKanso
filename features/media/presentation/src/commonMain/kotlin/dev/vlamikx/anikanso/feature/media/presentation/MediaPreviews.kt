// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.media.presentation

import androidx.compose.runtime.Composable
import dev.vlamikx.anikanso.core.designsystem.preview.AniKansoPreview
import dev.vlamikx.anikanso.core.designsystem.preview.FormFactorPreviews
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.designsystem.theme.ColorSource
import dev.vlamikx.anikanso.core.model.AiringEpisode
import dev.vlamikx.anikanso.core.model.MediaCard
import dev.vlamikx.anikanso.core.model.MediaCover
import dev.vlamikx.anikanso.core.model.MediaFormat
import dev.vlamikx.anikanso.core.model.MediaSeason
import dev.vlamikx.anikanso.core.model.MediaSource
import dev.vlamikx.anikanso.core.model.MediaStatus
import dev.vlamikx.anikanso.core.model.MediaTitle
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.PartialDate
import dev.vlamikx.anikanso.core.model.Season
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.core.ui.LoadFailure
import dev.vlamikx.anikanso.feature.media.domain.MediaLink
import dev.vlamikx.anikanso.feature.media.domain.MediaStudio
import dev.vlamikx.anikanso.feature.media.domain.MediaTag
import dev.vlamikx.anikanso.feature.media.domain.MediaTop
import dev.vlamikx.anikanso.feature.media.domain.Trailer
import dev.vlamikx.anikanso.feature.profile.api.Heart
import kotlinx.datetime.TimeZone
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

@FormFactorPreviews
@Composable
internal fun MediaScreenPreview() {
    MediaPreview(PreviewPage.copy(favourite = Heart(isFavourite = true, canToggle = true)))
}

/** Dark is black here. */
@FormFactorPreviews
@Composable
internal fun MediaPureBlackPreview() {
    val page = PreviewPage.copy(favourite = Heart(isFavourite = false, canToggle = true))
    AniKansoTheme(colorSource = ColorSource.Vermilion, pureBlack = true) { MediaScreen(page, onEvent = {}) }
}

/** A long title, without a banner, a colour and half of the numbers. Its heart is disabled, as it is offline. */
@FormFactorPreviews
@Composable
internal fun MediaSparsePreview() {
    val media = PreviewMedia.copy(
        type = MediaType.MANGA,
        format = MediaFormat.MANGA,
        title = MediaTitle(romaji = PREVIEW_LONG_TITLE, english = null, native = null),
        cover = MediaCover(medium = null, large = null, extraLarge = null, color = null),
        episodes = null,
        nextAiringEpisode = null,
        weightedScore = null,
    )
    MediaPreview(
        PreviewPage.copy(
            media = media,
            favourite = Heart(isFavourite = false, canToggle = false),
            top = TopContent.Loaded(PreviewTop.copy(bannerImage = null, meanScore = null)),
        ),
    )
}

@FormFactorPreviews
@Composable
internal fun MediaBlurredPreview() {
    MediaPreview(PreviewPage.copy(media = PreviewMedia.copy(isAdult = true)))
}

@FormFactorPreviews
@Composable
internal fun MediaRevealedPreview() {
    MediaPreview(PreviewPage.copy(media = PreviewMedia.copy(isAdult = true), revealed = true))
}

/** What a list stored of the title, while the rest of the page is fetched. */
@FormFactorPreviews
@Composable
internal fun MediaCardOnlyPreview() {
    MediaPreview(PreviewPage.copy(top = TopContent.Loading))
}

@FormFactorPreviews
@Composable
internal fun MediaCardOnlyFailedPreview() {
    MediaPreview(PreviewPage.copy(top = TopContent.Failed(LoadFailure.Offline)))
}

@Composable
internal fun MediaPreview(state: MediaState) {
    AniKansoPreview { MediaScreen(state, onEvent = {}) }
}

internal val PreviewNow = Instant.fromEpochSeconds(1_800_000_000)

/** Never loaded: the screenshot test draws a picture of its own instead. */
internal const val PREVIEW_URL = "https://example.com/picture.png"

private const val PREVIEW_LONG_TITLE =
    "The Lighthouse Keeper Who Was Reborn as the Only Postbox in a Village That Sends No Letters"

internal val PreviewMedia = MediaCard(
    id = 1,
    type = MediaType.ANIME,
    format = MediaFormat.TV,
    status = MediaStatus.RELEASING,
    isAdult = false,
    title = MediaTitle(romaji = "Tomoshibi no Yūbinkyoku", english = "The Lantern Post Office", native = "灯火の郵便局"),
    cover = MediaCover(medium = PREVIEW_URL, large = PREVIEW_URL, extraLarge = PREVIEW_URL, color = "#1a78bb"),
    episodes = 12,
    chapters = null,
    volumes = null,
    startYear = 2027,
    weightedScore = 84,
    genres = listOf("Drama", "Mystery", "Slice of Life", "Supernatural", "Adventure"),
    nextAiringEpisode = AiringEpisode(episode = 7, airingAt = PreviewNow + 2.days + 4.hours),
)

private const val PREVIEW_SYNOPSIS = "<p>A post office at the end of a pier sends letters to <i>the past</i>, and " +
    "<b>nobody</b> there knows who built it.<br><br>The one who did is <span class='markdown_spoiler'><span>the " +
    "clerk's own grandchild</span></span>, as the last letter says. Until it arrives, there are a hundred others to " +
    "carry, each from someone who never got to say what they meant, and each with a lamp to light on the way.<br><br>" +
    "(Source: <a href='https://example.com/'>The Pier Gazette</a>)</p>"

private val PreviewTags = listOf(
    "Iyashikei", "Female Protagonist", "Time Manipulation", "Work", "Rural", "Tragedy", "Coastal", "Ensemble Cast",
    "Philosophy", "Episodic", "Primarily Adult Cast", "Found Family", "Lost Letters", "Secret Identity",
).mapIndexed { index, name ->
    MediaTag(name, rank = 97 - 3 * index, description = "About it.", isSpoiler = index > 11)
}

internal val PreviewTop = MediaTop(
    bannerImage = PREVIEW_URL,
    duration = 24,
    meanScore = 85,
    popularity = 125_312,
    favourites = 3_649,
    description = PREVIEW_SYNOPSIS,
    trailer = Trailer("https://example.com/", "YouTube", PREVIEW_URL),
    startDate = PartialDate(2026, month = 11, day = 28),
    endDate = PartialDate(2027, month = 2),
    season = Season(MediaSeason.FALL, 2026),
    studios = listOf(MediaStudio(1, "Studio Pier")),
    producers = listOf("Harbour Pictures", "Lamplight Music", "Seven Tides").map { MediaStudio(2, it) },
    source = MediaSource.LIGHT_NOVEL,
    synonyms = listOf("Post Office at the End of the Pier", "Tomopos"),
    tags = PreviewTags,
    links = listOf(
        MediaLink("https://example.com/", "Crunchyroll", language = null, isStreaming = true),
        MediaLink("https://example.com/", "Netflix", language = "English", isStreaming = true),
        MediaLink("https://example.com/", "Official Site", language = "Japanese", isStreaming = false),
        MediaLink("https://example.com/", "Twitter", language = "Japanese", isStreaming = false),
    ),
)

internal val PreviewPage = MediaState.Page(
    media = PreviewMedia,
    titleLanguage = TitleLanguage.ENGLISH,
    top = TopContent.Loaded(PreviewTop),
    now = PreviewNow,
    timeZone = TimeZone.UTC,
)
