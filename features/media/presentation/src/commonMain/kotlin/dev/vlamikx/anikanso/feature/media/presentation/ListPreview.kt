// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.media.presentation

import androidx.compose.runtime.Composable
import androidx.paging.LoadState
import androidx.paging.LoadStates
import androidx.paging.PagingData
import androidx.paging.compose.collectAsLazyPagingItems
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.designsystem.theme.ColorSource
import dev.vlamikx.anikanso.core.model.VoiceActorLanguage
import dev.vlamikx.anikanso.feature.media.domain.MediaListContext
import dev.vlamikx.anikanso.feature.media.domain.MediaListItem
import dev.vlamikx.anikanso.feature.media.domain.MediaListKind
import kotlinx.coroutines.flow.flowOf

/** The list of [kind] in a preview, with the first [items] of what it has. */
@Composable
internal fun MediaListPreview(
    kind: MediaListKind,
    items: Int = PREVIEW_ITEMS,
    refresh: LoadState = Idle,
    append: LoadState = Idle,
    pureBlack: Boolean = false,
) {
    val shown = previewItems(kind).take(items)
    AniKansoTheme(colorSource = ColorSource.Vermilion, pureBlack = pureBlack) {
        MediaListScreen(
            items = flowOf(PagingData.from(shown, LoadStates(refresh, prepend = Idle, append)))
                .collectAsLazyPagingItems(),
            state = MediaListState(
                kind = kind,
                context = MediaListContext(PreviewMedia, PreviewSections.titleLanguage, PreviewSections.nameLanguage),
                voiceActors = VoiceActorLanguage.JAPANESE,
            ),
            onEvent = {},
        )
    }
}

/** The items of the page's sections, over and over. */
private fun previewItems(kind: MediaListKind): List<MediaListItem> = List(PREVIEW_ITEMS) { position ->
    when (kind) {
        MediaListKind.CHARACTERS ->
            MediaListItem.Character(position, PreviewSections.characters?.items.orEmpty().atPlace(position))

        MediaListKind.STAFF -> MediaListItem.Staff(position, PreviewSections.staff?.items.orEmpty().atPlace(position))

        MediaListKind.RELATIONS -> PreviewSections.relations?.items.orEmpty().atPlace(position).let {
            MediaListItem.Title(position, it.media, it.relation)
        }

        MediaListKind.RECOMMENDATIONS ->
            MediaListItem.Title(position, PreviewTitles.atPlace(position), relation = null)
    }
}

private fun <T> List<T>.atPlace(position: Int): T = this[position % size]

private const val PREVIEW_ITEMS = 24
private val Idle = LoadState.NotLoading(endOfPaginationReached = false)
