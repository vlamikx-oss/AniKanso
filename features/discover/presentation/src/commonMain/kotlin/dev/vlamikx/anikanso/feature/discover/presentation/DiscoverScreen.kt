// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.discover.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import dev.vlamikx.anikanso.core.designsystem.component.RefreshBox
import dev.vlamikx.anikanso.core.designsystem.component.ScreenScaffold
import dev.vlamikx.anikanso.core.designsystem.motion.movingItem
import dev.vlamikx.anikanso.core.designsystem.preview.AniKansoPreview
import dev.vlamikx.anikanso.core.designsystem.preview.FormFactorPreviews
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.model.MediaCard
import dev.vlamikx.anikanso.core.model.MediaCover
import dev.vlamikx.anikanso.core.model.MediaFormat
import dev.vlamikx.anikanso.core.model.MediaTitle
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.core.ui.AppShortcuts
import dev.vlamikx.anikanso.core.ui.KeyboardShortcutAction
import dev.vlamikx.anikanso.core.ui.LoadFailure
import dev.vlamikx.anikanso.core.ui.LocalAniListCountdown
import dev.vlamikx.anikanso.core.ui.media.TypeSwitch
import dev.vlamikx.anikanso.feature.discover.domain.LandingRow
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.flowOf
import kotlin.time.Duration.Companion.seconds

/**
 * Discover's landing: the field that opens the search, the switch between anime and manga, and the rows of the one it is
 * set to. Ctrl+F opens the search too. Pulling down or Ctrl+R fetches the rows on screen again.
 */
@Composable
internal fun DiscoverScreen(state: DiscoverState, onEvent: (DiscoverEvent) -> Unit, modifier: Modifier = Modifier) {
    KeyboardShortcutAction(AppShortcuts.Refresh) { onEvent(DiscoverEvent.Refresh) }
    KeyboardShortcutAction(AppShortcuts.Search) { onEvent(DiscoverEvent.SearchClicked) }
    ScreenScaffold(
        modifier = modifier.testTag(TestTags.SCREEN),
        topBar = { OpenSearchField(onClick = { onEvent(DiscoverEvent.SearchClicked) }) },
    ) { contentPadding ->
        RefreshBox(
            refreshing = state.refreshing,
            onRefresh = { onEvent(DiscoverEvent.Refresh) },
            modifier = Modifier.fillMaxSize(),
        ) {
            val motion = MaterialTheme.motionScheme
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
                        library = state.library,
                        actions = LandingRowActions(
                            onRetry = { onEvent(DiscoverEvent.Retry(shown.row)) },
                            onSeeAll = { onEvent(DiscoverEvent.SeeAllClicked(shown.row)) },
                            onOpenMedia = { onEvent(DiscoverEvent.MediaClicked(it)) },
                            onMenu = onEvent,
                        ),
                        modifier = movingItem(motion),
                    )
                }
            }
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

/** Every row of [type], in the state of the first one: they load at the same time, and an outage fails them all. */
@Composable
internal fun DiscoverPreview(content: RowContent, type: MediaType = MediaType.ANIME, library: ViewerLibrary? = null) {
    AniKansoPreview {
        DiscoverScreen(
            state = DiscoverState(
                type = type,
                rows = LandingRow.of(type).map { ShownRow(it, content) }.toImmutableList(),
                library = library,
            ),
            onEvent = {},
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
