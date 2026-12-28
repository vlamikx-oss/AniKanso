// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.credits.presentation

import androidx.compose.runtime.Composable
import androidx.paging.LoadState
import androidx.paging.LoadStates
import androidx.paging.PagingData
import androidx.paging.compose.collectAsLazyPagingItems
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.designsystem.theme.ColorSource
import dev.vlamikx.anikanso.core.model.MediaCard
import dev.vlamikx.anikanso.core.model.MediaCover
import dev.vlamikx.anikanso.core.model.MediaFormat
import dev.vlamikx.anikanso.core.model.MediaTitle
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.feature.credits.domain.PersonMedia
import dev.vlamikx.anikanso.feature.credits.domain.PlayedCharacter
import kotlinx.coroutines.flow.flowOf

// What the previews of a character, a staff member and a studio share.

/** The page with [media] and [characters], both loading as [loadStates] say. */
@Composable
internal fun PersonPreview(
    state: PersonState,
    media: List<PersonMedia> = emptyList(),
    loadStates: LoadStates = LoadStates(Idle, Idle, Idle),
    characters: List<PlayedCharacter> = emptyList(),
    pureBlack: Boolean = false,
) {
    AniKansoTheme(colorSource = ColorSource.Vermilion, pureBlack = pureBlack) {
        PersonScreen(
            lists = PersonLists(
                media = flowOf(PagingData.from(media, loadStates)).collectAsLazyPagingItems(),
                characters = flowOf(PagingData.from(characters, loadStates)).collectAsLazyPagingItems(),
            ),
            state = state,
            onEvent = {},
        )
    }
}

internal fun previewTitle(position: Int): MediaCard = MediaCard(
    id = position,
    type = MediaType.ANIME,
    format = PreviewFormats[position % PreviewFormats.size],
    status = null,
    isAdult = false,
    title = PreviewTitles[position % PreviewTitles.size],
    cover = MediaCover("medium", "large", "extraLarge", "#e4a15d"),
    episodes = null,
    chapters = null,
    volumes = null,
    startYear = null,
    weightedScore = (88 - position).takeIf { position != 2 },
    genres = emptyList(),
    nextAiringEpisode = null,
)

internal val PreviewTitles = listOf(
    "The Lantern Keeper’s Apprentice",
    "Harbour Lights",
    "The Lantern Post Office at the End of the Pier",
    "Paper Moon",
).map { MediaTitle(it, null, null) }

private val PreviewFormats = listOf(MediaFormat.TV, MediaFormat.MOVIE, MediaFormat.TV, MediaFormat.ONA)

internal const val PREVIEW_TITLES = 18
internal val Idle = LoadState.NotLoading(endOfPaginationReached = false)
