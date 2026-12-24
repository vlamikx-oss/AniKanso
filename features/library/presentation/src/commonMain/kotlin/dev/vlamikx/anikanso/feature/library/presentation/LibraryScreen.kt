// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.presentation

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.plus
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import dev.vlamikx.anikanso.core.designsystem.component.AdaptiveGrid
import dev.vlamikx.anikanso.core.designsystem.component.CenteredPane
import dev.vlamikx.anikanso.core.designsystem.component.ContextMenuItem
import dev.vlamikx.anikanso.core.designsystem.component.LabeledAction
import dev.vlamikx.anikanso.core.designsystem.component.LapsedBanner
import dev.vlamikx.anikanso.core.designsystem.component.LoginPage
import dev.vlamikx.anikanso.core.designsystem.component.RefreshBox
import dev.vlamikx.anikanso.core.designsystem.component.ScreenScaffold
import dev.vlamikx.anikanso.core.designsystem.component.StatePage
import dev.vlamikx.anikanso.core.designsystem.icon.AppIcons
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.model.ListLayout
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.resources.generated.resources.edit_entry
import dev.vlamikx.anikanso.core.resources.generated.resources.retry
import dev.vlamikx.anikanso.core.ui.AppShortcuts
import dev.vlamikx.anikanso.core.ui.KeyboardShortcutAction
import dev.vlamikx.anikanso.core.ui.WaitingChanges
import dev.vlamikx.anikanso.core.ui.media.CompactItem
import dev.vlamikx.anikanso.core.ui.media.LoadingLibraryItems
import dev.vlamikx.anikanso.core.ui.media.StandardItem
import dev.vlamikx.anikanso.core.ui.media.TypeSwitch
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.Res
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.browse_discover
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.empty_anime
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.empty_manga
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.empty_tab
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.guest_line
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.guest_title
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.library_title
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.load_failed
import kotlinx.collections.immutable.persistentListOf
import org.jetbrains.compose.resources.stringResource
import dev.vlamikx.anikanso.core.resources.generated.resources.Res as SharedRes

/** The Library: the Viewer's anime or manga in tabs, or the login card for a Guest. */
@Composable
internal fun LibraryScreen(state: LibraryState, onEvent: (LibraryEvent) -> Unit, modifier: Modifier = Modifier) {
    when (state) {
        LibraryState.Guest -> GuestLibrary(onEvent, modifier.testTag(TestTags.SCREEN))
        is LibraryState.Viewer -> ViewerLibrary(state, onEvent, modifier.testTag(TestTags.SCREEN))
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

/** The switch, the lapsed banner and the tabs stay in place over the rows. Pulling down or Ctrl+R starts a Sync. */
@OptIn(ExperimentalMaterial3Api::class) // `TopAppBar`, as above.
@Composable
private fun ViewerLibrary(
    state: LibraryState.Viewer,
    onEvent: (LibraryEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    KeyboardShortcutAction(AppShortcuts.Refresh) { onEvent(LibraryEvent.Refresh) }
    ScreenScaffold(
        modifier = modifier,
        topBar = {
            Column {
                TopAppBar(
                    title = { TypeSwitch(state.type, onPick = { onEvent(LibraryEvent.TypePicked(it)) }) },
                    actions = {
                        WaitingChanges(
                            count = state.waitingChanges,
                            lapsed = state.lapsed,
                            onSyncNow = { onEvent(LibraryEvent.Refresh) },
                            onLogIn = { onEvent(LibraryEvent.LogInClicked) },
                        )
                        SortMenu(state.sort, onPick = { onEvent(LibraryEvent.SortPicked(it)) })
                        LayoutToggle(state.layout, onPick = { onEvent(LibraryEvent.LayoutPicked(it)) })
                    },
                )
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
            Content(state, onEvent, contentPadding)
        }
    }
}

@Composable
private fun Content(state: LibraryState.Viewer, onEvent: (LibraryEvent) -> Unit, contentPadding: PaddingValues) {
    when (val content = state.content) {
        LibraryContent.Loading -> LoadingLibraryItems(state.layout, contentPadding)

        is LibraryContent.Failed -> StatePage(
            icon = AppIcons.Error,
            title = stringResource(Res.string.load_failed),
            contentPadding = contentPadding,
            action = LabeledAction(stringResource(SharedRes.string.retry)) { onEvent(LibraryEvent.Retry) }
                .takeIf { content.canRetry },
        )

        LibraryContent.Empty -> StatePage(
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
            StatePage(content.selected.icon, stringResource(Res.string.empty_tab), contentPadding)
        } else {
            // Each tab starts at its top, and so does each sort.
            key(state.type, content.selected, state.sort) { Rows(content, state, onEvent, contentPadding) }
        }
    }
}

@Composable
private fun Rows(
    content: LibraryContent.Loaded,
    state: LibraryState.Viewer,
    onEvent: (LibraryEvent) -> Unit,
    contentPadding: PaddingValues,
) {
    val editLabel = stringResource(SharedRes.string.edit_entry)
    AdaptiveGrid(
        modifier = Modifier.fillMaxSize(),
        state = rememberLazyGridState(),
        contentPadding = contentPadding + PaddingValues(AniKansoTheme.spacing.medium),
    ) {
        items(content.items, key = { it.media.id }) { item ->
            val open = { onEvent(LibraryEvent.TitleClicked(item.media.id)) }
            val plusOne = { onEvent(LibraryEvent.PlusOneClicked(item.media.id)) }
            val menu = persistentListOf(
                ContextMenuItem(editLabel) { onEvent(LibraryEvent.EditClicked(item.media.id)) },
            )
            when (state.layout) {
                ListLayout.Standard -> StandardItem(item, state.now, open, onPlusOne = plusOne, contextMenu = menu)
                ListLayout.Compact -> CompactItem(item, open, onPlusOne = plusOne, contextMenu = menu)
            }
        }
    }
}
