// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.profile.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.platform.testTag
import dev.vlamikx.anikanso.core.designsystem.component.CenteredPane
import dev.vlamikx.anikanso.core.designsystem.component.ControlHint
import dev.vlamikx.anikanso.core.designsystem.component.LapsedBanner
import dev.vlamikx.anikanso.core.designsystem.component.LoginCard
import dev.vlamikx.anikanso.core.designsystem.component.ScreenScaffold
import dev.vlamikx.anikanso.core.designsystem.icon.AppIcons
import dev.vlamikx.anikanso.core.designsystem.preview.AniKansoPreview
import dev.vlamikx.anikanso.core.designsystem.preview.FormFactorPreviews
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.model.ScoreFormat
import dev.vlamikx.anikanso.core.ui.AppShortcuts
import dev.vlamikx.anikanso.core.ui.KeyboardShortcutAction
import dev.vlamikx.anikanso.core.ui.LoadFailure
import dev.vlamikx.anikanso.core.ui.LoadFailureMessage
import dev.vlamikx.anikanso.feature.profile.domain.ProfileViewer
import dev.vlamikx.anikanso.feature.profile.presentation.generated.resources.Res
import dev.vlamikx.anikanso.feature.profile.presentation.generated.resources.guest_line
import dev.vlamikx.anikanso.feature.profile.presentation.generated.resources.guest_title
import dev.vlamikx.anikanso.feature.profile.presentation.generated.resources.profile_title
import dev.vlamikx.anikanso.feature.profile.presentation.generated.resources.settings
import org.jetbrains.compose.resources.stringResource

/** Profile: the Viewer's page, or the login card for a Guest. */
@Composable
internal fun ProfileScreen(
    state: ProfileState,
    onEvent: (ProfileEvent) -> Unit,
    modifier: Modifier = Modifier,
    snackbarHost: @Composable () -> Unit = {},
) {
    when (state) {
        ProfileState.Guest -> GuestProfile(onEvent, modifier.testTag(TestTags.SCREEN))
        is ProfileState.Viewer -> ViewerProfile(state, onEvent, modifier.testTag(TestTags.SCREEN), snackbarHost)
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
        Page(contentPadding) {
            LoginCard(
                title = stringResource(Res.string.guest_title),
                line = stringResource(Res.string.guest_line),
                onLogIn = { onEvent(ProfileEvent.LogInClicked) },
                modifier = Modifier.padding(AniKansoTheme.spacing.medium),
            )
        }
    }
}

/** The banner, which reaches the top of the window, over the cards. Pulling down or Ctrl+R fetches the Stats again. */
@OptIn(ExperimentalMaterial3Api::class) // `PullToRefreshBox`, as above.
@Composable
private fun ViewerProfile(
    state: ProfileState.Viewer,
    onEvent: (ProfileEvent) -> Unit,
    modifier: Modifier,
    snackbarHost: @Composable () -> Unit,
) {
    KeyboardShortcutAction(AppShortcuts.Refresh) { onEvent(ProfileEvent.Refresh) }
    ScreenScaffold(modifier = modifier, topBar = {}, snackbarHost = snackbarHost) { contentPadding ->
        PullToRefreshBox(
            isRefreshing = state.refreshing,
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
                    }
                }
            }
        }
    }
}

@Composable
private fun StatsCards(state: ProfileState.Viewer, onEvent: (ProfileEvent) -> Unit) {
    when (val stats = state.stats) {
        StatsContent.Loading -> LoadingStatsCards()

        is StatsContent.Failed -> LoadFailureMessage(stats.failure, onRetry = { onEvent(ProfileEvent.Retry) })

        StatsContent.Missing -> Unit

        // The Viewer's row comes before their Stats, which need it.
        is StatsContent.Loaded -> if (state.viewer != null) {
            AnimeCard(stats.anime, state.viewer.scoreFormat)
            MangaCard(stats.manga, state.viewer.scoreFormat)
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
        IconButton(onClick = onClick, modifier = label.pointerHoverIcon(PointerIcon.Hand)) {
            Icon(AppIcons.Settings.painter(filled = true), contentDescription = null)
        }
    }
}

@FormFactorPreviews
@Composable
internal fun ProfileScreenPreview() {
    ProfilePreview(PreviewPage)
}

@FormFactorPreviews
@Composable
internal fun ProfileSmileysPreview() {
    ProfilePreview(PreviewPage.copy(viewer = PreviewViewer.copy(scoreFormat = ScoreFormat.POINT_3)))
}

@FormFactorPreviews
@Composable
internal fun ProfileLoadingPreview() {
    ProfilePreview(ProfileState.Viewer())
}

/** Without a banner, an avatar or a page on AniList, as in the Offline sample, and with an empty manga list. */
@FormFactorPreviews
@Composable
internal fun ProfileEmptyPreview() {
    ProfilePreview(
        ProfileState.Viewer(
            viewer = PreviewViewer.copy(avatarMedium = null, avatarLarge = null, bannerImage = null, siteUrl = null),
            stats = StatsContent.Loaded(PreviewAnime.copy(meanScore = 0.0), Totals(0, 0, 0.0)),
        ),
    )
}

@FormFactorPreviews
@Composable
internal fun ProfileFailedPreview() {
    ProfilePreview(PreviewPage.copy(stats = StatsContent.Failed(LoadFailure.Offline)))
}

@FormFactorPreviews
@Composable
internal fun ProfileLapsedPreview() {
    ProfilePreview(PreviewPage.copy(lapsed = true))
}

@FormFactorPreviews
@Composable
internal fun ProfileGuestPreview() {
    ProfilePreview(ProfileState.Guest)
}

@Composable
private fun ProfilePreview(state: ProfileState) {
    AniKansoPreview { ProfileScreen(state = state, onEvent = {}) }
}

private val PreviewViewer = ProfileViewer(
    name = "kanso_reader",
    // Never loaded: a preview has no network, and the screenshot test draws a picture of its own instead.
    avatarMedium = "https://example.com/avatar.png",
    avatarLarge = null,
    bannerImage = "https://example.com/banner.png",
    siteUrl = "https://example.com",
    scoreFormat = ScoreFormat.POINT_10_DECIMAL,
)

private val PreviewAnime = Totals(titles = 23, amount = 71_136, meanScore = 80.2)

private val PreviewPage = ProfileState.Viewer(
    viewer = PreviewViewer,
    stats = StatsContent.Loaded(PreviewAnime, manga = Totals(titles = 10, amount = 2_395, meanScore = 90.0)),
)
