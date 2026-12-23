// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.discover.presentation

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.itemKey
import dev.vlamikx.anikanso.core.designsystem.component.AdaptiveGrid
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.model.PersonKind
import dev.vlamikx.anikanso.core.model.SearchType
import dev.vlamikx.anikanso.core.ui.media.CatalogueCard
import dev.vlamikx.anikanso.core.ui.media.CatalogueCardPlaceholder
import dev.vlamikx.anikanso.core.ui.media.PersonTile
import dev.vlamikx.anikanso.core.ui.media.PersonTileMinWidth
import dev.vlamikx.anikanso.core.ui.media.PersonTilePlaceholder
import dev.vlamikx.anikanso.core.ui.media.StudioRow
import dev.vlamikx.anikanso.core.ui.media.StudioRowPlaceholder
import dev.vlamikx.anikanso.feature.discover.domain.SearchResult

/** What a search found: titles as cards, characters and staff as portraits, or studios as lines of text. */
@Composable
internal fun ResultGrid(
    results: LazyPagingItems<SearchResult>,
    look: SearchLook,
    end: ListEnd,
    contentPadding: PaddingValues,
) {
    AdaptiveGrid(
        modifier = Modifier.fillMaxSize(),
        // By what is there, and not by the picked type: the results of the last one stay for a moment.
        minColumnWidth = columnWidth(portraits = results.peek(0).isPortrait()),
        contentPadding = contentPadding,
    ) {
        items(results.itemCount, key = results.itemKey { it.position }) { index ->
            results[index]?.let { Result(it, look, Modifier.testTag(TestTags.SEARCH_RESULT)) }
        }
        listEnd(end, onRetry = results::retry)
    }
}

/** Placeholders for the results of [type]. */
@Composable
internal fun LoadingResults(type: SearchType, look: SearchLook, contentPadding: PaddingValues) {
    val portraits = type == SearchType.CHARACTERS || type == SearchType.STAFF
    LoadingGrid(contentPadding, columnWidth(portraits)) {
        when (type) {
            SearchType.ANIME, SearchType.MANGA -> CatalogueCardPlaceholder(look.layout, Modifier.fillMaxWidth())
            SearchType.CHARACTERS, SearchType.STAFF -> PersonTilePlaceholder()
            SearchType.STUDIOS -> StudioRowPlaceholder()
        }
    }
}

@Composable
private fun Result(result: SearchResult, look: SearchLook, modifier: Modifier = Modifier) {
    when (result) {
        is SearchResult.Media -> CatalogueCard(result.media, look.titleLanguage, look.layout, modifier)

        is SearchResult.Person -> when (result.person.kind) {
            PersonKind.CHARACTER, PersonKind.STAFF -> PersonTile(result.person, look.nameLanguage, modifier)
            PersonKind.STUDIO -> StudioRow(result.person, modifier)
        }
    }
}

private fun SearchResult?.isPortrait(): Boolean =
    this is SearchResult.Person && person.kind != PersonKind.STUDIO

@Composable
private fun columnWidth(portraits: Boolean): Dp =
    if (portraits) PersonTileMinWidth else AniKansoTheme.sizes.minColumnWidth
