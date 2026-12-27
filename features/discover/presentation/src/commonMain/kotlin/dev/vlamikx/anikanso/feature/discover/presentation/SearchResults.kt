// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.discover.presentation

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.plus
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.itemKey
import dev.vlamikx.anikanso.core.designsystem.component.AdaptiveGrid
import dev.vlamikx.anikanso.core.designsystem.component.LabeledAction
import dev.vlamikx.anikanso.core.designsystem.component.RefreshBox
import dev.vlamikx.anikanso.core.designsystem.component.StateMessage
import dev.vlamikx.anikanso.core.designsystem.icon.AppIcons
import dev.vlamikx.anikanso.core.designsystem.motion.Swapping
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.model.MediaCard
import dev.vlamikx.anikanso.core.model.PersonCard
import dev.vlamikx.anikanso.core.model.PersonKind
import dev.vlamikx.anikanso.core.model.SearchType
import dev.vlamikx.anikanso.core.ui.AppShortcuts
import dev.vlamikx.anikanso.core.ui.KeyboardShortcutAction
import dev.vlamikx.anikanso.core.ui.media.CatalogueCard
import dev.vlamikx.anikanso.core.ui.media.CatalogueCardPlaceholder
import dev.vlamikx.anikanso.core.ui.media.PersonTile
import dev.vlamikx.anikanso.core.ui.media.PersonTileMinWidth
import dev.vlamikx.anikanso.core.ui.media.PersonTilePlaceholder
import dev.vlamikx.anikanso.core.ui.media.StudioRow
import dev.vlamikx.anikanso.core.ui.media.StudioRowPlaceholder
import dev.vlamikx.anikanso.core.ui.paging.FailedList
import dev.vlamikx.anikanso.core.ui.paging.ListEnd
import dev.vlamikx.anikanso.core.ui.paging.LoadingGrid
import dev.vlamikx.anikanso.core.ui.paging.PagedContent
import dev.vlamikx.anikanso.core.ui.paging.listEnd
import dev.vlamikx.anikanso.core.ui.paging.toContent
import dev.vlamikx.anikanso.feature.discover.domain.SearchFilters
import dev.vlamikx.anikanso.feature.discover.domain.SearchResult
import dev.vlamikx.anikanso.feature.discover.presentation.generated.resources.Res
import dev.vlamikx.anikanso.feature.discover.presentation.generated.resources.clear_filters
import dev.vlamikx.anikanso.feature.discover.presentation.generated.resources.no_results
import org.jetbrains.compose.resources.stringResource

/** The results of a search that looks for something, or why there are none. Pulling down or Ctrl+R searches again. */
@Composable
internal fun Results(
    results: LazyPagingItems<SearchResult>,
    state: SearchState,
    onEvent: (SearchEvent) -> Unit,
    contentPadding: PaddingValues,
) {
    // With no results the screen itself says that it loads, or why it can't, so there is no refresh to follow.
    val refresh = { if (results.itemCount > 0) onEvent(SearchEvent.Refresh) else results.refresh() }
    KeyboardShortcutAction(AppShortcuts.Refresh, refresh)
    RefreshBox(state.refreshing, onRefresh = refresh, modifier = Modifier.fillMaxSize()) {
        // Drawn in the wrong layout first, the list would jump.
        val look = state.look ?: return@RefreshBox
        val spacing = AniKansoTheme.spacing
        val gridPadding = contentPadding +
            PaddingValues(start = spacing.medium, top = spacing.small, end = spacing.medium, bottom = spacing.medium)
        Swapping(results.loadState.toContent(results.itemCount)) { content ->
            when (content) {
                PagedContent.Loading -> LoadingResults(state.type, look, gridPadding)

                is PagedContent.Failed -> FailedList(content.failure, results::refresh, contentPadding)

                // In a list, so that it can be pulled down too.
                PagedContent.Empty -> LazyColumn(Modifier.fillMaxSize(), contentPadding = contentPadding) {
                    item {
                        StateMessage(
                            icon = AppIcons.Search,
                            title = stringResource(Res.string.no_results),
                            modifier = Modifier.fillParentMaxSize(),
                            action = LabeledAction(stringResource(Res.string.clear_filters)) {
                                onEvent(SearchEvent.FiltersPicked(SearchFilters()))
                            }.takeIf { state.isFiltered },
                        )
                    }
                }

                is PagedContent.Items -> ResultGrid(results, content.end, gridPadding) { result ->
                    when (result) {
                        is SearchResult.Media -> MediaResult(result.media, look, state.library, onEvent)
                        is SearchResult.Person -> PersonResult(result.person, look, onEvent)
                    }
                }
            }
        }
    }
}

/**
 * What a search found, as [item] draws it: titles as cards, characters and staff as portraits, or studios as lines of
 * text.
 */
@Composable
private fun ResultGrid(
    results: LazyPagingItems<SearchResult>,
    end: ListEnd,
    contentPadding: PaddingValues,
    item: @Composable (SearchResult) -> Unit,
) {
    AdaptiveGrid(
        modifier = Modifier.fillMaxSize(),
        // By what is there, and not by the picked type: the results of the last one stay for a moment. None are
        // there while the list fades out.
        minColumnWidth = columnWidth(portraits = (if (results.itemCount > 0) results.peek(0) else null).isPortrait()),
        contentPadding = contentPadding,
    ) {
        items(results.itemCount, key = results.itemKey { it.position }) { index ->
            results[index]?.let { item(it) }
        }
        listEnd(end, onRetry = results::retry)
    }
}

/** Placeholders for the results of [type]. */
@Composable
private fun LoadingResults(type: SearchType, look: SearchLook, contentPadding: PaddingValues) {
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
private fun MediaResult(media: MediaCard, look: SearchLook, library: ViewerLibrary?, onEvent: (SearchEvent) -> Unit) {
    CatalogueCard(
        media = media,
        titleLanguage = look.titleLanguage,
        layout = look.layout,
        modifier = Modifier.testTag(TestTags.SEARCH_RESULT),
        status = library?.statuses?.get(media.id),
        contextMenu = mediaMenu(media, look.titleLanguage, library, onEvent),
        longPress = editEntry(media, library, onEvent),
        onClick = { onEvent(SearchEvent.MediaClicked(media.id)) },
    )
}

@Composable
private fun PersonResult(person: PersonCard, look: SearchLook, onEvent: (SearchEvent) -> Unit) {
    val modifier = Modifier.testTag(TestTags.SEARCH_RESULT)
    when (person.kind) {
        PersonKind.CHARACTER ->
            PersonTile(person, look.nameLanguage, modifier) { onEvent(SearchEvent.CharacterClicked(person.id)) }

        PersonKind.STAFF -> PersonTile(person, look.nameLanguage, modifier)

        PersonKind.STUDIO -> StudioRow(person, modifier)
    }
}

private fun SearchResult?.isPortrait(): Boolean = this is SearchResult.Person && person.kind != PersonKind.STUDIO

private fun columnWidth(portraits: Boolean): Dp =
    if (portraits) PersonTileMinWidth else AniKansoTheme.sizes.minColumnWidth
