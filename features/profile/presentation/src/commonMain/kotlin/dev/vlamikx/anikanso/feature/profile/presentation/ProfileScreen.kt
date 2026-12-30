// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.profile.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.platform.testTag
import dev.vlamikx.anikanso.core.designsystem.component.CenteredPane
import dev.vlamikx.anikanso.core.designsystem.component.ControlHint
import dev.vlamikx.anikanso.core.designsystem.component.LapsedBanner
import dev.vlamikx.anikanso.core.designsystem.component.LoginPage
import dev.vlamikx.anikanso.core.designsystem.component.RefreshBox
import dev.vlamikx.anikanso.core.designsystem.component.ScreenScaffold
import dev.vlamikx.anikanso.core.designsystem.icon.AppIcons
import dev.vlamikx.anikanso.core.designsystem.motion.Appearing
import dev.vlamikx.anikanso.core.designsystem.motion.Swapping
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.ui.AppShortcuts
import dev.vlamikx.anikanso.core.ui.KeyboardShortcutAction
import dev.vlamikx.anikanso.core.ui.LoadFailureMessage
import dev.vlamikx.anikanso.feature.profile.presentation.generated.resources.Res
import dev.vlamikx.anikanso.feature.profile.presentation.generated.resources.guest_line
import dev.vlamikx.anikanso.feature.profile.presentation.generated.resources.guest_title
import dev.vlamikx.anikanso.feature.profile.presentation.generated.resources.profile_title
import dev.vlamikx.anikanso.feature.profile.presentation.generated.resources.settings
import org.jetbrains.compose.resources.stringResource

/** Profile: the Viewer's page, or the login card for a Guest. */
@Composable
internal fun ProfileScreen(state: ProfileState, onEvent: (ProfileEvent) -> Unit, modifier: Modifier = Modifier) {
    when (state) {
        ProfileState.Guest -> GuestProfile(onEvent, modifier.testTag(TestTags.SCREEN))
        is ProfileState.Viewer -> ViewerProfile(state, onEvent, modifier.testTag(TestTags.SCREEN))
    }
}

// `TopAppBar` is experimental in Material 3. Every opt-in is allowed where an API needs it (ADR-0014).
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GuestProfile(onEvent: (ProfileEvent) -> Unit, modifier: Modifier = Modifier) {
    ScreenScaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(Res.string.profile_title)) },
                actions = { SettingsButton(onClick = { onEvent(ProfileEvent.SettingsClicked) }) },
            )
        },
    ) { contentPadding ->
        LoginPage(
            title = stringResource(Res.string.guest_title),
            line = stringResource(Res.string.guest_line),
            onLogIn = { onEvent(ProfileEvent.LogInClicked) },
            contentPadding = contentPadding,
        )
    }
}

/** The banner, which reaches the top of the window, over the cards. Pulling down or Ctrl+R fetches the Stats again. */
@Composable
private fun ViewerProfile(state: ProfileState.Viewer, onEvent: (ProfileEvent) -> Unit, modifier: Modifier = Modifier) {
    KeyboardShortcutAction(AppShortcuts.Refresh) { onEvent(ProfileEvent.Refresh) }
    ScreenScaffold(modifier = modifier, topBar = {}) { contentPadding ->
        RefreshBox(
            refreshing = state.refreshing,
            onRefresh = { onEvent(ProfileEvent.Refresh) },
            modifier = Modifier.fillMaxSize(),
        ) {
            Page(contentPadding) {
                Column {
                    ProfileHeader(state.viewer, onEvent)
                    Column(
                        modifier = Modifier.padding(AniKansoTheme.spacing.medium),
                        verticalArrangement = Arrangement.spacedBy(AniKansoTheme.spacing.medium),
                    ) {
                        if (state.lapsed) LapsedBanner(onLogIn = { onEvent(ProfileEvent.LogInClicked) })
                        StatsCards(state, onEvent)
                        FavouritesCard(state.favourites, onClick = { onEvent(ProfileEvent.FavouritesClicked) })
                    }
                }
            }
        }
    }
}

@Composable
private fun ColumnScope.StatsCards(state: ProfileState.Viewer, onEvent: (ProfileEvent) -> Unit) {
    // The Viewer's row comes before their Stats, which need it.
    val isMissing = state.stats == StatsContent.Missing || (state.viewer == null && state.stats is StatsContent.Loaded)
    Appearing(state.stats.takeUnless { isMissing }) { shown ->
        Swapping(shown) { stats ->
            when (stats) {
                StatsContent.Loading -> LoadingStatsCards()

                is StatsContent.Failed -> LoadFailureMessage(stats.failure, onRetry = { onEvent(ProfileEvent.Retry) })

                StatsContent.Missing -> Unit

                is StatsContent.Loaded -> state.viewer?.let { viewer ->
                    Column(verticalArrangement = Arrangement.spacedBy(AniKansoTheme.spacing.medium)) {
                        AnimeCard(stats.anime, viewer.scoreFormat) {
                            onEvent(ProfileEvent.StatsClicked(MediaType.ANIME))
                        }
                        MangaCard(stats.manga, viewer.scoreFormat) {
                            onEvent(ProfileEvent.StatsClicked(MediaType.MANGA))
                        }
                    }
                }
            }
        }
    }
}

/** One scrolling column of at most the maximum content width. The mouse wheel scrolls it from beside it, too. */
@Composable
private fun Page(contentPadding: PaddingValues, content: @Composable () -> Unit) {
    CenteredPane(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(contentPadding),
        content = content,
    )
}

/** The gear. */
@Composable
internal fun SettingsButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    ControlHint(stringResource(Res.string.settings), modifier) { label ->
        IconButton(
            onClick = onClick,
            modifier = label.testTag(TestTags.OPEN_SETTINGS).pointerHoverIcon(PointerIcon.Hand),
        ) {
            Icon(AppIcons.Settings.painter(filled = true), contentDescription = null)
        }
    }
}
