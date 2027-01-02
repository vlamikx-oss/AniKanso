// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.media.presentation

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import dev.vlamikx.anikanso.core.designsystem.component.CenteredPane
import dev.vlamikx.anikanso.core.designsystem.component.LabeledAction
import dev.vlamikx.anikanso.core.designsystem.component.RefreshBox
import dev.vlamikx.anikanso.core.designsystem.component.ScreenScaffold
import dev.vlamikx.anikanso.core.designsystem.component.StateMessage
import dev.vlamikx.anikanso.core.designsystem.icon.AppIcons
import dev.vlamikx.anikanso.core.designsystem.motion.Appearing
import dev.vlamikx.anikanso.core.designsystem.motion.Swapping
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.designsystem.theme.CoverTheme
import dev.vlamikx.anikanso.core.model.shownIn
import dev.vlamikx.anikanso.core.resources.generated.resources.log_in
import dev.vlamikx.anikanso.core.resources.generated.resources.not_on_anilist
import dev.vlamikx.anikanso.core.ui.AppShortcuts
import dev.vlamikx.anikanso.core.ui.BackButton
import dev.vlamikx.anikanso.core.ui.KeyboardShortcutAction
import dev.vlamikx.anikanso.core.ui.LoadFailureMessage
import dev.vlamikx.anikanso.core.ui.LoadingMessage
import dev.vlamikx.anikanso.core.ui.media.coverColor
import dev.vlamikx.anikanso.feature.media.domain.MediaTop
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.Res
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.adult_hidden
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.adult_hidden_line
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.settings
import org.jetbrains.compose.resources.stringResource
import dev.vlamikx.anikanso.core.resources.generated.resources.Res as SharedRes

/**
 * Media details: the page of an anime or manga in the colours of its cover, or why there is none. Pulling down or Ctrl+R
 * fetches it again. The button at the top shares the link when the device [can][canShare], and copies it otherwise.
 */
@Composable
internal fun MediaScreen(
    state: MediaState,
    onEvent: (MediaEvent) -> Unit,
    modifier: Modifier = Modifier,
    canShare: Boolean = true,
) {
    KeyboardShortcutAction(AppShortcuts.Refresh) { onEvent(MediaEvent.Refresh) }
    CoverTheme((state as? MediaState.Page)?.media?.coverColor()) {
        when (state) {
            MediaState.Opening -> Box(modifier.fillMaxSize())
            is MediaState.Page -> DetailsPage(state, onEvent, canShare, modifier.testTag(TestTags.SCREEN))
            else -> WithoutPage(state, onEvent, modifier.testTag(TestTags.SCREEN))
        }
    }
}

/** The page under its bar, which stays while it scrolls. */
@Composable
private fun DetailsPage(
    page: MediaState.Page,
    onEvent: (MediaEvent) -> Unit,
    canShare: Boolean,
    modifier: Modifier = Modifier,
) {
    val scroll = rememberScrollState()
    val bar = remember(scroll) { UnderBar(scroll) }
    OpenedPicture(page, onClose = { onEvent(MediaEvent.PictureClosed) })
    ScreenScaffold(modifier = modifier, topBar = {}) { contentPadding ->
        Box(Modifier.fillMaxSize()) {
            BannerBar(page.media.title.shownIn(page.titleLanguage), bar, onEvent, canShare, page.heart)
            RefreshBox(
                refreshing = page.refreshing,
                onRefresh = { onEvent(MediaEvent.Refresh) },
                modifier = Modifier.fillMaxSize(),
            ) {
                // The wheel scrolls the page from beside it, too.
                Column(Modifier.fillMaxSize().verticalScroll(scroll).padding(contentPadding)) {
                    MediaHero(page, bar, onEvent)
                    CenteredPane {
                        Column {
                            Appearing(page.entry) { entry ->
                                EntryCard(
                                    media = page.media,
                                    entry = entry,
                                    onEvent = onEvent,
                                    modifier = Modifier
                                        .padding(horizontal = AniKansoTheme.spacing.medium)
                                        .padding(top = AniKansoTheme.spacing.medium),
                                )
                            }
                            StatStrip(page)
                            Swapping(page.top) { top ->
                                when (top) {
                                    is TopContent.Loaded -> Sections(page, top.top, scroll, onEvent)

                                    TopContent.Loading -> LoadingMessage()

                                    TopContent.NotFound -> NotFoundMessage()

                                    is TopContent.Failed ->
                                        LoadFailureMessage(top.failure, onRetry = { onEvent(MediaEvent.Retry) })
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** What the request for the top of the page brought, below its numbers, and then what the second one does. */
@Composable
private fun Sections(page: MediaState.Page, top: MediaTop, scroll: ScrollState, onEvent: (MediaEvent) -> Unit) {
    val spacing = AniKansoTheme.spacing
    Column(
        modifier = Modifier.padding(start = spacing.medium, end = spacing.medium, bottom = spacing.medium),
        verticalArrangement = Arrangement.spacedBy(spacing.medium),
    ) {
        SynopsisCard(page, top, onEvent)
        InfoCard(page, top, onEvent)
        TagsCard(top.tags, page.unfolded, onEvent)
        StreamingCard(page.media.type, top.links, onEvent)
        LinksCard(top.links, onEvent)
        LowerSections(page.lower, page.media.type, scroll, onEvent, canEdit = page.canEdit, unfolded = page.unfolded)
    }
}

/** Why there is no page, or that it loads, under a bar with the way back. */
// `TopAppBar` is experimental in Material 3. Every opt-in is allowed where an API needs it (ADR-0014).
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WithoutPage(state: MediaState, onEvent: (MediaEvent) -> Unit, modifier: Modifier = Modifier) {
    ScreenScaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = {},
                navigationIcon = { BackButton(onClick = { onEvent(MediaEvent.BackClicked) }) },
            )
        },
    ) { contentPadding ->
        val inside = Modifier.padding(contentPadding)
        when (state) {
            MediaState.Loading -> LoadingMessage(inside)
            is MediaState.Failed -> LoadFailureMessage(state.failure, { onEvent(MediaEvent.Retry) }, inside)
            MediaState.NotFound -> NotFoundMessage(inside)
            is MediaState.Hidden -> HiddenMessage(state.isGuest, onEvent, inside)
            is MediaState.Page, MediaState.Opening -> Unit
        }
    }
}

/** It has no "Retry": AniList would say the same again. */
@Composable
private fun NotFoundMessage(modifier: Modifier = Modifier) {
    StateMessage(AppIcons.Error, stringResource(SharedRes.string.not_on_anilist), modifier)
}

@Composable
private fun HiddenMessage(isGuest: Boolean, onEvent: (MediaEvent) -> Unit, modifier: Modifier = Modifier) {
    StateMessage(
        icon = AppIcons.Hide,
        title = stringResource(Res.string.adult_hidden),
        modifier = modifier,
        line = if (isGuest) null else stringResource(Res.string.adult_hidden_line),
        action = if (isGuest) {
            LabeledAction(stringResource(SharedRes.string.log_in)) { onEvent(MediaEvent.LogInClicked) }
        } else {
            LabeledAction(stringResource(Res.string.settings)) { onEvent(MediaEvent.SettingsClicked) }
        },
    )
}
