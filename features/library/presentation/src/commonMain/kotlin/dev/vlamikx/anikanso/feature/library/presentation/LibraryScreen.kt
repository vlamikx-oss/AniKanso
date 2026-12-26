// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.presentation

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fitInside
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.plus
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.WindowInsetsRulers
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.progressBarRangeInfo
import dev.vlamikx.anikanso.core.designsystem.component.AdaptiveGrid
import dev.vlamikx.anikanso.core.designsystem.component.CenteredPane
import dev.vlamikx.anikanso.core.designsystem.component.ContextMenuItem
import dev.vlamikx.anikanso.core.designsystem.component.LabeledAction
import dev.vlamikx.anikanso.core.designsystem.component.LapsedBanner
import dev.vlamikx.anikanso.core.designsystem.component.LoginPage
import dev.vlamikx.anikanso.core.designsystem.component.RefreshBox
import dev.vlamikx.anikanso.core.designsystem.component.ScreenScaffold
import dev.vlamikx.anikanso.core.designsystem.component.StateMessage
import dev.vlamikx.anikanso.core.designsystem.icon.AppIcons
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.model.ListLayout
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.resources.generated.resources.retry
import dev.vlamikx.anikanso.core.ui.AppShortcuts
import dev.vlamikx.anikanso.core.ui.KeyboardShortcutAction
import dev.vlamikx.anikanso.core.ui.LoadingMessage
import dev.vlamikx.anikanso.core.ui.LocalAniListCountdown
import dev.vlamikx.anikanso.core.ui.WaitingChanges
import dev.vlamikx.anikanso.core.ui.media.CompactItem
import dev.vlamikx.anikanso.core.ui.media.CompactItemPlaceholder
import dev.vlamikx.anikanso.core.ui.media.LibraryItem
import dev.vlamikx.anikanso.core.ui.media.StandardItem
import dev.vlamikx.anikanso.core.ui.media.StandardItemPlaceholder
import dev.vlamikx.anikanso.core.ui.media.TypeSwitch
import dev.vlamikx.anikanso.feature.library.domain.LibrarySearch
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.Res
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.browse_discover
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.clear_search
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.edit_entry
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.empty_anime
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.empty_manga
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.empty_tab
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.found_count
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.found_in_every_status
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.guest_line
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.guest_title
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.library_title
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.load_failed
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.no_anime_matches_filters
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.no_anime_matches_query
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.no_manga_matches_filters
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.no_manga_matches_query
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import org.jetbrains.compose.resources.stringResource
import dev.vlamikx.anikanso.core.resources.generated.resources.Res as SharedRes

/** The Library: the Viewer's anime or manga in tabs, or the login card for a Guest. */
@Composable
internal fun LibraryScreen(
    state: LibraryState,
    onEvent: (LibraryEvent) -> Unit,
    modifier: Modifier = Modifier,
    searchText: TextFieldState = rememberSearchText(state),
) {
    when (state) {
        LibraryState.Guest -> GuestLibrary(onEvent, modifier.testTag(TestTags.SCREEN))
        is LibraryState.Viewer -> ViewerLibrary(state, searchText, onEvent, modifier.testTag(TestTags.SCREEN))
    }
}

// `TopAppBar` is experimental in Material 3. Every opt-in is allowed where an API needs it (ADR-0014).
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GuestLibrary(onEvent: (LibraryEvent) -> Unit, modifier: Modifier = Modifier) {
    ScreenScaffold(
        modifier = modifier,
        topBar = { TopAppBar(title = { Text(stringResource(Res.string.library_title)) }) },
    ) { contentPadding ->
        LoginPage(
            title = stringResource(Res.string.guest_title),
            line = stringResource(Res.string.guest_line),
            onLogIn = { onEvent(LibraryEvent.LogInClicked) },
            contentPadding = contentPadding,
        )
    }
}

/**
 * What is typed in the search of this [state]. Each search starts empty, also when Android has kept the text of one that
 * was open as the app ended.
 */
@Composable
private fun rememberSearchText(state: LibraryState): TextFieldState =
    key((state as? LibraryState.Viewer)?.search?.openedAt) { rememberTextFieldState() }

/**
 * The switch or the search, the lapsed banner and the tabs stay in place over the rows. Pulling down or Ctrl+R starts a
 * Sync.
 */
@OptIn(ExperimentalMaterial3Api::class) // `TopAppBar`, as above.
@Composable
private fun ViewerLibrary(
    state: LibraryState.Viewer,
    searchText: TextFieldState,
    onEvent: (LibraryEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    KeyboardShortcutAction(AppShortcuts.Refresh) { onEvent(LibraryEvent.Refresh) }
    ScreenScaffold(
        // Above the on-screen keyboard of the search.
        modifier = if (state.search == null) modifier else modifier.fitInside(WindowInsetsRulers.Ime.current),
        topBar = {
            Column {
                if (state.search != null && state.type != null) {
                    // So is what else it keeps, such as an open picker.
                    key(state.search.openedAt) {
                        LibrarySearchBar(state.type, state.search, searchText, onEvent)
                    }
                } else {
                    LibraryTopBar(state, onEvent)
                }
                if (state.lapsed) {
                    CenteredPane {
                        LapsedBanner(
                            onLogIn = { onEvent(LibraryEvent.LogInClicked) },
                            modifier = Modifier.padding(horizontal = AniKansoTheme.spacing.medium),
                        )
                    }
                }
                if (state.content is LibraryContent.Loaded && state.type != null) {
                    LibraryTabs(
                        type = state.type,
                        tabs = state.content.tabs,
                        selected = state.content.selected,
                        onPick = { onEvent(LibraryEvent.TabPicked(it)) },
                    )
                }
            }
        },
    ) { contentPadding ->
        RefreshBox(
            refreshing = state.refreshing,
            onRefresh = { onEvent(LibraryEvent.Refresh) },
            modifier = Modifier.fillMaxSize(),
        ) {
            Content(
                state = state,
                onEvent = onEvent,
                onClearSearch = {
                    searchText.clearText()
                    onEvent(LibrarySearchEvent.Cleared)
                },
                contentPadding = contentPadding,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class) // `TopAppBar`, as above.
@Composable
private fun LibraryTopBar(state: LibraryState.Viewer, onEvent: (LibraryEvent) -> Unit) {
    TopAppBar(
        title = { TypeSwitch(state.type, onPick = { onEvent(LibraryEvent.TypePicked(it)) }) },
        actions = {
            WaitingChanges(
                count = state.waitingChanges,
                lapsed = state.lapsed,
                onSyncNow = { onEvent(LibraryEvent.Refresh) },
                onLogIn = { onEvent(LibraryEvent.LogInClicked) },
            )
            SearchButton(onClick = { onEvent(LibrarySearchEvent.Opened) })
            SortMenu(state.sort, onPick = { onEvent(LibraryEvent.SortPicked(it)) })
            LayoutToggle(state.layout, onPick = { onEvent(LibraryEvent.LayoutPicked(it)) })
        },
    )
}

@Composable
private fun Content(
    state: LibraryState.Viewer,
    onEvent: (LibraryEvent) -> Unit,
    onClearSearch: () -> Unit,
    contentPadding: PaddingValues,
) {
    when (val content = state.content) {
        LibraryContent.Loading -> LoadingRows(state.layout, contentPadding)

        is LibraryContent.Failed -> Message(
            icon = AppIcons.Error,
            title = stringResource(Res.string.load_failed),
            contentPadding = contentPadding,
            action = LabeledAction(stringResource(SharedRes.string.retry)) { onEvent(LibraryEvent.Retry) }
                .takeIf { content.canRetry },
        )

        LibraryContent.Empty -> Message(
            icon = AppIcons.Library,
            title = stringResource(
                if (state.type == MediaType.MANGA) Res.string.empty_manga else Res.string.empty_anime,
            ),
            contentPadding = contentPadding,
            action = LabeledAction(stringResource(Res.string.browse_discover)) {
                onEvent(LibraryEvent.BrowseDiscoverClicked)
            },
        )

        is LibraryContent.Loaded -> if (content.items.isEmpty()) {
            Message(content.selected.icon, stringResource(Res.string.empty_tab), contentPadding)
        } else {
            // Each tab starts at its top, and so does each sort.
            key(state.type, content.selected, state.sort) { Rows(content.items, state, onEvent, contentPadding) }
        }

        is LibraryContent.Found -> if (content.items.isEmpty()) {
            Message(
                icon = AppIcons.Search,
                title = content.search.nothingFound(state.type),
                contentPadding = contentPadding,
                action = LabeledAction(stringResource(Res.string.clear_search), onClearSearch),
            )
        } else {
            // So does each search.
            key(content.search, state.sort) {
                Rows(content.items, state, onEvent, contentPadding, count = content.countText())
            }
        }
    }
}

/** That this search finds nothing in the Library of the [type]: by its query, or by the filters when it has none. */
@Composable
private fun LibrarySearch.nothingFound(type: MediaType?): String {
    val isManga = type == MediaType.MANGA
    return if (query.isEmpty()) {
        stringResource(if (isManga) Res.string.no_manga_matches_filters else Res.string.no_anime_matches_filters)
    } else {
        stringResource(if (isManga) Res.string.no_manga_matches_query else Res.string.no_anime_matches_query, query)
    }
}

/** How many were found, and until some statuses are picked, that they may have any. */
@Composable
private fun LibraryContent.Found.countText(): String {
    val everyStatus = search.filters.statuses.isEmpty()
    return stringResource(if (everyStatus) Res.string.found_in_every_status else Res.string.found_count, items.size)
}

@Composable
private fun Rows(
    rows: ImmutableList<LibraryItem>,
    state: LibraryState.Viewer,
    onEvent: (LibraryEvent) -> Unit,
    contentPadding: PaddingValues,
    count: String? = null,
) {
    val editLabel = stringResource(Res.string.edit_entry)
    AdaptiveGrid(
        modifier = Modifier.fillMaxSize(),
        state = rememberLazyGridState(),
        contentPadding = contentPadding + PaddingValues(AniKansoTheme.spacing.medium),
    ) {
        if (count != null) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Text(
                    text = count,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        }
        items(rows, key = { it.media.id }) { item ->
            val open = { onEvent(LibraryEvent.TitleClicked(item.media.id)) }
            val plusOne = { onEvent(LibraryEvent.PlusOneClicked(item.media.id)) }
            val edit = ContextMenuItem(editLabel) { onEvent(LibraryEvent.EditClicked(item.media.id)) }
            val menu = persistentListOf(edit)
            when (state.layout) {
                ListLayout.Standard -> StandardItem(
                    item = item,
                    now = state.now,
                    onClick = open,
                    onPlusOne = plusOne,
                    contextMenu = menu,
                    longPress = edit,
                )

                ListLayout.Compact -> CompactItem(
                    item = item,
                    onClick = open,
                    onPlusOne = plusOne,
                    contextMenu = menu,
                    longPress = edit,
                )
            }
        }
    }
}

/** Placeholders, or the time left while AniList asks the app to wait. */
@Composable
private fun LoadingRows(layout: ListLayout, contentPadding: PaddingValues) {
    val wait by LocalAniListCountdown.current.collectAsState(initial = null)
    if (wait != null) {
        LoadingMessage(Modifier.padding(contentPadding))
    } else {
        AdaptiveGrid(
            // A screen reader hears that something is loading, once.
            modifier = Modifier
                .fillMaxSize()
                .clearAndSetSemantics { progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate },
            contentPadding = contentPadding + PaddingValues(AniKansoTheme.spacing.medium),
        ) {
            items(PLACEHOLDERS) {
                when (layout) {
                    ListLayout.Standard -> StandardItemPlaceholder()
                    ListLayout.Compact -> CompactItemPlaceholder()
                }
            }
        }
    }
}

/** A message in place of the rows. It scrolls as they do, so that pulling it down starts a Sync too. */
@Composable
private fun Message(icon: AppIcons, title: String, contentPadding: PaddingValues, action: LabeledAction? = null) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val windowHeight = maxHeight
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            StateMessage(icon, title, Modifier.heightIn(min = windowHeight).padding(contentPadding), action = action)
        }
    }
}

/** More than fit in any window. */
private const val PLACEHOLDERS = 30
