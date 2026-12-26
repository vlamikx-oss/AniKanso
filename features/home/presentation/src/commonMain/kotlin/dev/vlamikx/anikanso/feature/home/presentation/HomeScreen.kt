// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.home.presentation

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.plus
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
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
import dev.vlamikx.anikanso.core.resources.generated.resources.edit_entry
import dev.vlamikx.anikanso.core.resources.generated.resources.retry
import dev.vlamikx.anikanso.core.ui.AppShortcuts
import dev.vlamikx.anikanso.core.ui.KeyboardShortcutAction
import dev.vlamikx.anikanso.core.ui.WaitingChanges
import dev.vlamikx.anikanso.core.ui.media.CompactItem
import dev.vlamikx.anikanso.core.ui.media.LoadingLibraryItems
import dev.vlamikx.anikanso.core.ui.media.StandardItem
import dev.vlamikx.anikanso.feature.home.presentation.generated.resources.Res
import dev.vlamikx.anikanso.feature.home.presentation.generated.resources.browse_discover
import dev.vlamikx.anikanso.feature.home.presentation.generated.resources.caught_up
import dev.vlamikx.anikanso.feature.home.presentation.generated.resources.continue_title
import dev.vlamikx.anikanso.feature.home.presentation.generated.resources.empty_library
import dev.vlamikx.anikanso.feature.home.presentation.generated.resources.guest_line
import dev.vlamikx.anikanso.feature.home.presentation.generated.resources.guest_title
import dev.vlamikx.anikanso.feature.home.presentation.generated.resources.home_title
import dev.vlamikx.anikanso.feature.home.presentation.generated.resources.load_failed
import kotlinx.collections.immutable.persistentListOf
import org.jetbrains.compose.resources.stringResource
import dev.vlamikx.anikanso.core.resources.generated.resources.Res as SharedRes

/** Home: what the Viewer can continue, or the login card for a Guest. */
@Composable
internal fun HomeScreen(state: HomeState, onEvent: (HomeEvent) -> Unit, modifier: Modifier = Modifier) {
    when (state) {
        HomeState.Guest -> GuestHome(onEvent, modifier.testTag(TestTags.SCREEN))
        is HomeState.Viewer -> ViewerHome(state, onEvent, modifier.testTag(TestTags.SCREEN))
    }
}

// `TopAppBar` is experimental in Material 3. Every opt-in is allowed where an API needs it (ADR-0014).
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GuestHome(onEvent: (HomeEvent) -> Unit, modifier: Modifier = Modifier) {
    ScreenScaffold(
        modifier = modifier,
        topBar = { TopAppBar(title = { Text(stringResource(Res.string.home_title)) }) },
    ) { contentPadding ->
        LoginPage(
            title = stringResource(Res.string.guest_title),
            line = stringResource(Res.string.guest_line),
            onLogIn = { onEvent(HomeEvent.LogInClicked) },
            contentPadding = contentPadding,
            modifier = Modifier.testTag(TestTags.GUEST_CARD),
            secondaryAction = LabeledAction(
                label = stringResource(Res.string.browse_discover),
                onClick = { onEvent(HomeEvent.BrowseDiscoverClicked) },
            ),
        )
    }
}

/** The lapsed banner stays in place over the rows. Pulling down or Ctrl+R starts a Sync. */
@OptIn(ExperimentalMaterial3Api::class) // `TopAppBar`, as above.
@Composable
private fun ViewerHome(state: HomeState.Viewer, onEvent: (HomeEvent) -> Unit, modifier: Modifier = Modifier) {
    KeyboardShortcutAction(AppShortcuts.Refresh) { onEvent(HomeEvent.Refresh) }
    ScreenScaffold(
        modifier = modifier,
        topBar = {
            Column {
                TopAppBar(
                    title = { Text(stringResource(Res.string.home_title)) },
                    actions = {
                        WaitingChanges(
                            count = state.waitingChanges,
                            lapsed = state.lapsed,
                            onSyncNow = { onEvent(HomeEvent.Refresh) },
                            onLogIn = { onEvent(HomeEvent.LogInClicked) },
                        )
                    },
                )
                if (state.lapsed) {
                    CenteredPane {
                        LapsedBanner(
                            onLogIn = { onEvent(HomeEvent.LogInClicked) },
                            modifier = Modifier.padding(horizontal = AniKansoTheme.spacing.medium),
                        )
                    }
                }
            }
        },
    ) { contentPadding ->
        RefreshBox(
            refreshing = state.refreshing,
            onRefresh = { onEvent(HomeEvent.Refresh) },
            modifier = Modifier.fillMaxSize(),
        ) {
            Content(state, onEvent, contentPadding)
        }
    }
}

@Composable
private fun Content(state: HomeState.Viewer, onEvent: (HomeEvent) -> Unit, contentPadding: PaddingValues) {
    when (val content = state.content) {
        HomeContent.Loading -> LoadingLibraryItems(state.layout, contentPadding)

        is HomeContent.Failed -> StatePage(
            icon = AppIcons.Error,
            title = stringResource(Res.string.load_failed),
            contentPadding = contentPadding,
            action = LabeledAction(stringResource(SharedRes.string.retry)) { onEvent(HomeEvent.Retry) }
                .takeIf { content.canRetry },
        )

        HomeContent.Empty -> StatePage(
            icon = AppIcons.Library,
            title = stringResource(Res.string.empty_library),
            contentPadding = contentPadding,
            action = LabeledAction(stringResource(Res.string.browse_discover)) {
                onEvent(HomeEvent.BrowseDiscoverClicked)
            },
        )

        is HomeContent.CaughtUp -> StatePage(
            icon = AppIcons.CaughtUp,
            title = stringResource(Res.string.caught_up),
            contentPadding = contentPadding,
            line = content.next?.inWords(state.now),
        )

        is HomeContent.Loaded -> Sections(content, state, onEvent, contentPadding)
    }
}

@Composable
private fun Sections(
    content: HomeContent.Loaded,
    state: HomeState.Viewer,
    onEvent: (HomeEvent) -> Unit,
    contentPadding: PaddingValues,
) {
    val editLabel = stringResource(SharedRes.string.edit_entry)
    val haptics = LocalHapticFeedback.current
    AdaptiveGrid(
        modifier = Modifier.fillMaxSize(),
        contentPadding = contentPadding + PaddingValues(AniKansoTheme.spacing.medium),
    ) {
        item(key = CONTINUE, span = { GridItemSpan(maxLineSpan) }) {
            Text(
                text = stringResource(Res.string.continue_title),
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleMedium,
            )
        }
        items(content.continued, key = { it.media.id }) { item ->
            val open = { onEvent(HomeEvent.TitleClicked(item.media.id)) }
            val plusOne = {
                // A light tick, on every version of Android that the app runs on.
                haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
                onEvent(HomeEvent.PlusOneClicked(item.media.id))
            }
            val edit = ContextMenuItem(editLabel) { onEvent(HomeEvent.EditClicked(item.media.id)) }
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

private const val CONTINUE = "continue"
