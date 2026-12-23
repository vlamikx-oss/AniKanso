// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.discover.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import dev.vlamikx.anikanso.core.designsystem.component.RefreshBox
import dev.vlamikx.anikanso.core.designsystem.component.ScreenScaffold
import dev.vlamikx.anikanso.core.designsystem.icon.AppIcons
import dev.vlamikx.anikanso.core.designsystem.preview.AniKansoPreview
import dev.vlamikx.anikanso.core.designsystem.preview.FormFactorPreviews
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.model.MediaCard
import dev.vlamikx.anikanso.core.model.MediaCover
import dev.vlamikx.anikanso.core.model.MediaFormat
import dev.vlamikx.anikanso.core.model.MediaTitle
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.core.resources.generated.resources.retry
import dev.vlamikx.anikanso.core.ui.AppShortcuts
import dev.vlamikx.anikanso.core.ui.KeyboardShortcutAction
import dev.vlamikx.anikanso.core.ui.LoadFailure
import dev.vlamikx.anikanso.core.ui.LocalAniListCountdown
import dev.vlamikx.anikanso.core.ui.media.TypeSwitch
import dev.vlamikx.anikanso.core.ui.refreshMessage
import dev.vlamikx.anikanso.feature.discover.domain.LandingRow
import dev.vlamikx.anikanso.feature.discover.presentation.generated.resources.Res
import dev.vlamikx.anikanso.feature.discover.presentation.generated.resources.search_placeholder
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.flowOf
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Duration.Companion.seconds
import dev.vlamikx.anikanso.core.resources.generated.resources.Res as SharedRes

/**
 * Discover's landing: the field that opens the search, the switch between anime and manga, and the rows of the one it is
 * set to. Pulling down or Ctrl+R fetches the rows on screen again.
 */
@Composable
internal fun DiscoverScreen(
    state: DiscoverState,
    onEvent: (DiscoverEvent) -> Unit,
    modifier: Modifier = Modifier,
    snackbarHost: @Composable () -> Unit = {},
) {
    KeyboardShortcutAction(AppShortcuts.Refresh) { onEvent(DiscoverEvent.Refresh) }
    ScreenScaffold(
        modifier = modifier.testTag(TestTags.SCREEN),
        topBar = { OpenSearchField(onClick = { onEvent(DiscoverEvent.SearchClicked) }) },
        snackbarHost = snackbarHost,
    ) { contentPadding ->
        RefreshBox(
            refreshing = state.refreshing,
            onRefresh = { onEvent(DiscoverEvent.Refresh) },
            modifier = Modifier.fillMaxSize(),
        ) {
            val listState = rememberLazyListState()
            ReportRowsOnScreen(listState) { onEvent(DiscoverEvent.RowsOnScreen(it)) }
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                state = listState,
                contentPadding = contentPadding,
                verticalArrangement = Arrangement.spacedBy(AniKansoTheme.spacing.large),
            ) {
                if (state.type != null) {
                    item {
                        TypeSwitch(
                            selected = state.type,
                            onPick = { onEvent(DiscoverEvent.TypePicked(it)) },
                            modifier = Modifier.padding(horizontal = AniKansoTheme.spacing.medium),
                        )
                    }
                }
                items(state.rows, key = { it.row }) { shown ->
                    LandingRowItem(
                        shown = shown,
                        onRetry = { onEvent(DiscoverEvent.Retry(shown.row)) },
                        // The screen of a whole Season isn't there yet.
                        onSeeAll = shown.row.chart?.let { chart -> { onEvent(DiscoverEvent.SeeAllClicked(chart)) } },
                    )
                }
            }
        }
    }
}

/** Looks like the search field and opens the search, in the place of a top bar. */
// `TopAppBarDefaults` is experimental in Material 3. Every opt-in is allowed where an API needs it (ADR-0014).
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun OpenSearchField(onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        modifier = Modifier
            .windowInsetsPadding(TopAppBarDefaults.windowInsets)
            .padding(AniKansoTheme.spacing.medium)
            .widthIn(max = AniKansoTheme.sizes.maxContentWidth)
            .fillMaxWidth()
            .pointerHoverIcon(PointerIcon.Hand)
            .semantics { role = Role.Button }
            .testTag(TestTags.OPEN_SEARCH),
        shape = CircleShape,
        color = colors.surfaceContainerHigh,
    ) {
        Row(
            modifier = Modifier.heightIn(min = 56.dp).padding(horizontal = AniKansoTheme.spacing.medium),
            horizontalArrangement = Arrangement.spacedBy(AniKansoTheme.spacing.medium),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(AppIcons.Search.painter(), contentDescription = null)
            Text(
                text = stringResource(Res.string.search_placeholder),
                color = colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodyLarge,
            )
        }
    }
}

/**
 * Tells [onChange] which rows are on screen, now and each time that changes. None are while the app is in the
 * background, so coming back to it counts as scrolling to the rows again. A list composes the rows just outside the
 * window ahead of time, so a row can't tell by itself.
 */
@Composable
private fun ReportRowsOnScreen(listState: LazyListState, onChange: (Set<LandingRow>) -> Unit) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val currentOnChange by rememberUpdatedState(onChange)
    LaunchedEffect(listState, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            try {
                snapshotFlow { listState.layoutInfo.visibleItemsInfo.mapNotNull { it.key as? LandingRow }.toSet() }
                    .collect { currentOnChange(it) }
            } finally {
                currentOnChange(emptySet())
            }
        }
    }
}

@FormFactorPreviews
@Composable
internal fun DiscoverScreenPreview() {
    DiscoverPreview(RowContent.Loaded(PreviewMedia, TitleLanguage.ROMAJI))
}

@FormFactorPreviews
@Composable
internal fun DiscoverMangaPreview() {
    DiscoverPreview(RowContent.Loaded(PreviewMedia, TitleLanguage.ROMAJI), type = MediaType.MANGA)
}

@FormFactorPreviews
@Composable
internal fun DiscoverLoadingPreview() {
    DiscoverPreview(RowContent.Loading)
}

@FormFactorPreviews
@Composable
internal fun DiscoverWaitingPreview() {
    CompositionLocalProvider(LocalAniListCountdown provides flowOf(42.seconds)) {
        DiscoverPreview(RowContent.Loading)
    }
}

@FormFactorPreviews
@Composable
internal fun DiscoverOfflinePreview() {
    DiscoverPreview(RowContent.Failed(LoadFailure.Offline))
}

@FormFactorPreviews
@Composable
internal fun DiscoverNotAnsweringPreview() {
    DiscoverPreview(RowContent.Failed(LoadFailure.NotAnswering))
}

@FormFactorPreviews
@Composable
internal fun DiscoverFailedPreview() {
    DiscoverPreview(RowContent.Failed(LoadFailure.Other))
}

@FormFactorPreviews
@Composable
internal fun DiscoverRefreshFailedPreview() {
    DiscoverPreview(RowContent.Loaded(PreviewMedia, TitleLanguage.ROMAJI)) {
        Snackbar(
            modifier = Modifier.padding(12.dp),
            action = {
                TextButton(onClick = {}) {
                    Text(stringResource(SharedRes.string.retry), color = SnackbarDefaults.actionColor)
                }
            },
        ) { Text(stringResource(LoadFailure.Offline.refreshMessage)) }
    }
}

/** Every row of [type], in the state of the first one: they load at the same time, and an outage fails them all. */
@Composable
private fun DiscoverPreview(
    content: RowContent,
    type: MediaType = MediaType.ANIME,
    snackbarHost: @Composable () -> Unit = {},
) {
    AniKansoPreview {
        DiscoverScreen(
            state = DiscoverState(type, LandingRow.of(type).map { ShownRow(it, content) }.toImmutableList()),
            onEvent = {},
            snackbarHost = snackbarHost,
        )
    }
}

/** Invented titles with every fact a card can show, but no score for some. */
internal val PreviewMedia: ImmutableList<MediaCard> = listOf(
    "The Lantern Keeper’s Apprentice" to 87,
    "Harbour Lights" to 91,
    "I Was Reborn as the Weather Forecast and Now Everyone Plans Their Picnics Around Me" to 68,
    "Midnight Greenhouse" to null,
    "Clockwork Orchard" to 74,
    "Paper Boats" to 80,
    "Snow on the Signal Tower" to 77,
    "The Last Ferry" to 83,
    "Fox and Ferryman" to null,
    "Glass Kites" to 65,
    "A Year of Small Doors" to 79,
    "Tidewater" to 72,
).mapIndexed { index, (title, score) ->
    MediaCard(
        id = index,
        type = MediaType.ANIME,
        format = MediaFormat.TV,
        status = null,
        isAdult = false,
        title = MediaTitle(romaji = title, english = null, native = null),
        // Never loaded: a preview has no network, and the screenshot test draws a picture of its own instead.
        cover = MediaCover(
            medium = "https://example.com/$index.png",
            large = null,
            extraLarge = null,
            color = "#1a78bb",
        ),
        episodes = 12 + index,
        chapters = null,
        volumes = null,
        startYear = 2026 - index,
        weightedScore = score,
        genres = listOf("Adventure", "Drama", "Fantasy"),
        nextAiringEpisode = null,
    )
}.toImmutableList()
