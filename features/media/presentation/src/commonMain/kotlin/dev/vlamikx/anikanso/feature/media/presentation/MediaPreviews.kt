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
import dev.vlamikx.anikanso.core.model.MediaStatus
import dev.vlamikx.anikanso.core.model.MediaTitle
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.core.ui.LoadFailure
import dev.vlamikx.anikanso.feature.media.domain.MediaTop
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

@FormFactorPreviews
@Composable
internal fun MediaScreenPreview() {
    MediaPreview(PreviewPage)
}

/** Dark is black here. */
@FormFactorPreviews
@Composable
internal fun MediaPureBlackPreview() {
    AniKansoTheme(colorSource = ColorSource.Vermilion, pureBlack = true) { MediaScreen(PreviewPage, onEvent = {}) }
}

/** A long title, without a banner, a colour and half of the numbers. */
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

private val PreviewNow = Instant.fromEpochSeconds(1_800_000_000)

/** Never loaded: the screenshot test draws a picture of its own instead. */
private const val PREVIEW_URL = "https://example.com/picture.png"

private const val PREVIEW_LONG_TITLE =
    "The Lighthouse Keeper Who Was Reborn as the Only Postbox in a Village That Sends No Letters"

private val PreviewMedia = MediaCard(
    id = 1,
    type = MediaType.ANIME,
    format = MediaFormat.TV,
    status = MediaStatus.RELEASING,
    isAdult = false,
    title = MediaTitle(romaji = "Tomoshibi no Yūbinkyoku", english = "The Lantern Post Office", native = null),
    cover = MediaCover(medium = PREVIEW_URL, large = PREVIEW_URL, extraLarge = PREVIEW_URL, color = "#1a78bb"),
    episodes = 12,
    chapters = null,
    volumes = null,
    startYear = 2027,
    weightedScore = 84,
    genres = listOf("Drama"),
    nextAiringEpisode = AiringEpisode(episode = 7, airingAt = PreviewNow + 2.days + 4.hours),
)

private val PreviewTop =
    MediaTop(bannerImage = PREVIEW_URL, duration = 24, meanScore = 85, popularity = 125_312, favourites = 3_649)

private val PreviewPage =
    MediaState.Page(PreviewMedia, TitleLanguage.ENGLISH, TopContent.Loaded(PreviewTop), now = PreviewNow)
