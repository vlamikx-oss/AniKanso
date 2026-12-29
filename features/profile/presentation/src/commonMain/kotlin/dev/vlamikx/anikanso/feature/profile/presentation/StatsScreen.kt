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
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.platform.testTag
import dev.vlamikx.anikanso.core.designsystem.component.CenteredPane
import dev.vlamikx.anikanso.core.designsystem.component.LapsedBanner
import dev.vlamikx.anikanso.core.designsystem.component.LoginPage
import dev.vlamikx.anikanso.core.designsystem.component.RefreshBox
import dev.vlamikx.anikanso.core.designsystem.component.ScreenScaffold
import dev.vlamikx.anikanso.core.designsystem.component.StatePage
import dev.vlamikx.anikanso.core.designsystem.icon.AppIcons
import dev.vlamikx.anikanso.core.designsystem.motion.Appearing
import dev.vlamikx.anikanso.core.designsystem.motion.Swapping
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.ui.AppShortcuts
import dev.vlamikx.anikanso.core.ui.BackButton
import dev.vlamikx.anikanso.core.ui.KeyboardShortcutAction
import dev.vlamikx.anikanso.core.ui.paging.FailedList
import dev.vlamikx.anikanso.feature.profile.presentation.generated.resources.Res
import dev.vlamikx.anikanso.feature.profile.presentation.generated.resources.guest_line
import dev.vlamikx.anikanso.feature.profile.presentation.generated.resources.guest_title
import dev.vlamikx.anikanso.feature.profile.presentation.generated.resources.stats_anime_title
import dev.vlamikx.anikanso.feature.profile.presentation.generated.resources.stats_manga_title
import dev.vlamikx.anikanso.feature.profile.presentation.generated.resources.stats_no_anime
import dev.vlamikx.anikanso.feature.profile.presentation.generated.resources.stats_no_manga
import dev.vlamikx.anikanso.feature.profile.presentation.generated.resources.stats_overview
import org.jetbrains.compose.resources.stringResource

/** The Viewer's Stats of one type in tabs, or the login card for a Guest. */
@Composable
internal fun StatsScreen(state: StatsState, onEvent: (StatsEvent) -> Unit, modifier: Modifier = Modifier) {
    ScreenScaffold(
        modifier = modifier.testTag(TestTags.STATS_SCREEN),
        topBar = {
            Column {
                StatsTopBar(state.type, onBack = { onEvent(StatsEvent.BackClicked) })
                if (state is StatsState.Viewer) {
                    Appearing(state.lapsed) {
                        CenteredPane {
                            LapsedBanner(
                                onLogIn = { onEvent(StatsEvent.LogInClicked) },
                                modifier = Modifier.padding(horizontal = AniKansoTheme.spacing.medium),
                            )
                        }
                    }
                    StatsTabs()
                }
            }
        },
    ) { contentPadding ->
        when (state) {
            is StatsState.Guest -> LoginPage(
                title = stringResource(Res.string.guest_title),
                line = stringResource(Res.string.guest_line),
                onLogIn = { onEvent(StatsEvent.LogInClicked) },
                contentPadding = contentPadding,
            )

            is StatsState.Viewer -> OverviewTab(state, onEvent, contentPadding)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class) // `TopAppBar`. Every opt-in is allowed where an API needs it (ADR-0014).
@Composable
private fun StatsTopBar(type: MediaType, onBack: () -> Unit) {
    val title = if (type == MediaType.ANIME) Res.string.stats_anime_title else Res.string.stats_manga_title
    TopAppBar(
        title = { Text(stringResource(title)) },
        navigationIcon = { BackButton(onBack) },
    )
}

@OptIn(ExperimentalMaterial3Api::class) // The scrolling tab row.
@Composable
private fun StatsTabs() {
    PrimaryScrollableTabRow(selectedTabIndex = 0, edgePadding = AniKansoTheme.spacing.medium) {
        Tab(
            selected = true,
            onClick = {},
            modifier = Modifier.pointerHoverIcon(PointerIcon.Hand),
            text = { Text(stringResource(Res.string.stats_overview), maxLines = 1) },
        )
    }
}

/** The totals over the charts. Pulling down or Ctrl+R fetches the Stats again. */
@Composable
private fun OverviewTab(state: StatsState.Viewer, onEvent: (StatsEvent) -> Unit, contentPadding: PaddingValues) {
    val refresh = { onEvent(StatsEvent.Refresh) }
    KeyboardShortcutAction(AppShortcuts.Refresh, refresh)
    RefreshBox(state.refreshing, onRefresh = refresh, modifier = Modifier.fillMaxSize()) {
        Swapping(state.overview, Modifier.fillMaxSize()) { overview ->
            when (overview) {
                OverviewContent.Loading -> OverviewPage(contentPadding) { LoadingOverview() }

                is OverviewContent.Failed ->
                    FailedList(overview.failure, onRetry = { onEvent(StatsEvent.Retry) }, contentPadding)

                OverviewContent.Missing -> Unit

                OverviewContent.Empty -> StatePage(
                    icon = AppIcons.Titles,
                    title = stringResource(
                        if (state.type == MediaType.ANIME) Res.string.stats_no_anime else Res.string.stats_no_manga,
                    ),
                    contentPadding = contentPadding,
                )

                is OverviewContent.Loaded -> OverviewPage(contentPadding) {
                    TotalTiles(state.type, overview.stats, overview.scoreFormat)
                    ChartCards(state.type, overview)
                }
            }
        }
    }
}

/** One scrolling page of at most the maximum content width. The mouse wheel scrolls it from beside it, too. */
@Composable
private fun OverviewPage(contentPadding: PaddingValues, content: @Composable () -> Unit) {
    CenteredPane(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(contentPadding)) {
        Column(
            modifier = Modifier.padding(AniKansoTheme.spacing.medium),
            verticalArrangement = Arrangement.spacedBy(AniKansoTheme.spacing.medium),
        ) { content() }
    }
}
