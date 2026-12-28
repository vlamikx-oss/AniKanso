// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.profile.presentation

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.plus
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import dev.vlamikx.anikanso.core.designsystem.component.AdaptiveGrid
import dev.vlamikx.anikanso.core.designsystem.component.CenteredPane
import dev.vlamikx.anikanso.core.designsystem.component.LapsedBanner
import dev.vlamikx.anikanso.core.designsystem.component.LoginPage
import dev.vlamikx.anikanso.core.designsystem.component.RefreshBox
import dev.vlamikx.anikanso.core.designsystem.component.ScreenScaffold
import dev.vlamikx.anikanso.core.designsystem.component.StatePage
import dev.vlamikx.anikanso.core.designsystem.icon.AppIcons
import dev.vlamikx.anikanso.core.designsystem.motion.Appearing
import dev.vlamikx.anikanso.core.designsystem.motion.Swapping
import dev.vlamikx.anikanso.core.designsystem.motion.movingItem
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.model.FavouriteKind
import dev.vlamikx.anikanso.core.model.PersonKind
import dev.vlamikx.anikanso.core.ui.AppShortcuts
import dev.vlamikx.anikanso.core.ui.BackButton
import dev.vlamikx.anikanso.core.ui.KeyboardShortcutAction
import dev.vlamikx.anikanso.core.ui.media.MediaPoster
import dev.vlamikx.anikanso.core.ui.media.MediaPosterPlaceholder
import dev.vlamikx.anikanso.core.ui.media.PersonTile
import dev.vlamikx.anikanso.core.ui.media.PersonTileMinWidth
import dev.vlamikx.anikanso.core.ui.media.PersonTilePlaceholder
import dev.vlamikx.anikanso.core.ui.media.StudioRow
import dev.vlamikx.anikanso.core.ui.media.StudioRowPlaceholder
import dev.vlamikx.anikanso.core.ui.media.posterColumnWidth
import dev.vlamikx.anikanso.core.ui.paging.FailedList
import dev.vlamikx.anikanso.core.ui.paging.LoadingGrid
import dev.vlamikx.anikanso.core.ui.paging.listEnd
import dev.vlamikx.anikanso.feature.profile.domain.Favourite
import dev.vlamikx.anikanso.feature.profile.presentation.generated.resources.Res
import dev.vlamikx.anikanso.feature.profile.presentation.generated.resources.favourites_anime
import dev.vlamikx.anikanso.feature.profile.presentation.generated.resources.favourites_characters
import dev.vlamikx.anikanso.feature.profile.presentation.generated.resources.favourites_empty_line
import dev.vlamikx.anikanso.feature.profile.presentation.generated.resources.favourites_manga
import dev.vlamikx.anikanso.feature.profile.presentation.generated.resources.favourites_no_anime
import dev.vlamikx.anikanso.feature.profile.presentation.generated.resources.favourites_no_characters
import dev.vlamikx.anikanso.feature.profile.presentation.generated.resources.favourites_no_manga
import dev.vlamikx.anikanso.feature.profile.presentation.generated.resources.favourites_no_staff
import dev.vlamikx.anikanso.feature.profile.presentation.generated.resources.favourites_no_studios
import dev.vlamikx.anikanso.feature.profile.presentation.generated.resources.favourites_staff
import dev.vlamikx.anikanso.feature.profile.presentation.generated.resources.favourites_studios
import dev.vlamikx.anikanso.feature.profile.presentation.generated.resources.favourites_title
import dev.vlamikx.anikanso.feature.profile.presentation.generated.resources.guest_line
import dev.vlamikx.anikanso.feature.profile.presentation.generated.resources.guest_title
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** The Viewer's Favourites, a tab for each kind, or the login card for a Guest. */
@Composable
internal fun FavouritesScreen(
    state: FavouritesState,
    onEvent: (FavouritesEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    ScreenScaffold(
        modifier = modifier.testTag(TestTags.FAVOURITES_SCREEN),
        topBar = {
            Column {
                FavouritesTopBar(onBack = { onEvent(FavouritesEvent.BackClicked) })
                if (state is FavouritesState.Viewer) {
                    Appearing(state.lapsed) {
                        CenteredPane {
                            LapsedBanner(
                                onLogIn = { onEvent(FavouritesEvent.LogInClicked) },
                                modifier = Modifier.padding(horizontal = AniKansoTheme.spacing.medium),
                            )
                        }
                    }
                    FavouritesTabs(state.tab, onPick = { onEvent(FavouritesEvent.TabPicked(it)) })
                }
            }
        },
    ) { contentPadding ->
        when (state) {
            FavouritesState.Guest -> LoginPage(
                title = stringResource(Res.string.guest_title),
                line = stringResource(Res.string.guest_line),
                onLogIn = { onEvent(FavouritesEvent.LogInClicked) },
                contentPadding = contentPadding,
            )

            is FavouritesState.Viewer -> OpenTab(state, onEvent, contentPadding)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class) // `TopAppBar`. Every opt-in is allowed where an API needs it (ADR-0014).
@Composable
private fun FavouritesTopBar(onBack: () -> Unit) {
    TopAppBar(
        title = { Text(stringResource(Res.string.favourites_title)) },
        navigationIcon = { BackButton(onBack) },
    )
}

@OptIn(ExperimentalMaterial3Api::class) // The scrolling tab row.
@Composable
private fun FavouritesTabs(selected: FavouriteKind, onPick: (FavouriteKind) -> Unit) {
    PrimaryScrollableTabRow(selectedTabIndex = selected.ordinal, edgePadding = AniKansoTheme.spacing.medium) {
        FavouriteKind.entries.forEach { kind ->
            Tab(
                selected = kind == selected,
                onClick = { onPick(kind) },
                modifier = Modifier.pointerHoverIcon(PointerIcon.Hand),
                text = { Text(stringResource(kind.label), maxLines = 1) },
                unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** The open tab. Pulling down or Ctrl+R fetches it again. Each tab keeps where it was scrolled to. */
@Composable
private fun OpenTab(state: FavouritesState.Viewer, onEvent: (FavouritesEvent) -> Unit, contentPadding: PaddingValues) {
    val refresh = { onEvent(FavouritesEvent.Refresh) }
    KeyboardShortcutAction(AppShortcuts.Refresh, refresh)
    val gridStates = FavouriteKind.entries.associateWith { rememberLazyGridState() }
    RefreshBox(state.refreshing, onRefresh = refresh, modifier = Modifier.fillMaxSize()) {
        Swapping(
            state = TabContent(state.tab, state.content),
            modifier = Modifier.fillMaxSize(),
            contentKey = { "${it.kind} ${it.content?.let { content -> content::class.simpleName }}" },
        ) { (kind, content) ->
            when (content) {
                // Read from the device in a moment, or never there while the Session is lapsed.
                null, FavouritesContent.Missing -> Unit

                FavouritesContent.Loading -> LoadingFavourites(kind, contentPadding)

                is FavouritesContent.Failed ->
                    FailedList(content.failure, onRetry = { onEvent(FavouritesEvent.Retry) }, contentPadding)

                FavouritesContent.Empty -> StatePage(
                    icon = AppIcons.Favourite,
                    title = stringResource(kind.emptyTitle),
                    contentPadding = contentPadding,
                    line = stringResource(Res.string.favourites_empty_line),
                )

                is FavouritesContent.Loaded -> FavouritesGrid(
                    kind,
                    content,
                    gridStates.getValue(kind),
                    onEvent,
                    contentPadding,
                )
            }
        }
    }
}

private data class TabContent(val kind: FavouriteKind, val content: FavouritesContent?)

@Composable
private fun FavouritesGrid(
    kind: FavouriteKind,
    content: FavouritesContent.Loaded,
    state: LazyGridState,
    onEvent: (FavouritesEvent) -> Unit,
    contentPadding: PaddingValues,
) {
    AdaptiveGrid(
        modifier = Modifier.fillMaxSize(),
        minColumnWidth = kind.columnWidth,
        state = state,
        contentPadding = contentPadding + PaddingValues(AniKansoTheme.spacing.medium),
        lineGap = kind.lineGap,
    ) {
        items(content.items, key = { it.id }) { favourite ->
            val modifier = movingItem(MaterialTheme.motionScheme).testTag(TestTags.FAVOURITE)
            when (favourite) {
                is Favourite.Media -> MediaPoster(
                    // The Viewer likes it, whatever others think.
                    media = favourite.card.copy(weightedScore = null),
                    titleLanguage = content.titleLanguage,
                    modifier = modifier,
                    fillsWidth = true,
                    onClick = { onEvent(FavouritesEvent.MediaClicked(favourite.card.id)) },
                )

                is Favourite.Person -> {
                    val person = favourite.card
                    val onClick = { onEvent(FavouritesEvent.PersonClicked(person.kind, person.id)) }
                    when (person.kind) {
                        PersonKind.CHARACTER, PersonKind.STAFF ->
                            PersonTile(person, content.nameLanguage, modifier, onClick)

                        PersonKind.STUDIO -> StudioRow(person, modifier, onClick)
                    }
                }
            }
        }
        listEnd(content.end, onRetry = { onEvent(FavouritesEvent.Retry) })
    }
}

@Composable
private fun LoadingFavourites(kind: FavouriteKind, contentPadding: PaddingValues) {
    LoadingGrid(
        contentPadding = contentPadding + PaddingValues(AniKansoTheme.spacing.medium),
        minColumnWidth = kind.columnWidth,
        lineGap = kind.lineGap,
    ) {
        when (kind) {
            FavouriteKind.ANIME, FavouriteKind.MANGA -> MediaPosterPlaceholder(fillsWidth = true)
            FavouriteKind.CHARACTER, FavouriteKind.STAFF -> PersonTilePlaceholder()
            FavouriteKind.STUDIO -> StudioRowPlaceholder()
        }
    }
}

private val Favourite.id: Int
    get() = when (this) {
        is Favourite.Media -> card.id
        is Favourite.Person -> card.id
    }

private val FavouriteKind.columnWidth: Dp
    @Composable
    @ReadOnlyComposable
    get() = when (this) {
        FavouriteKind.ANIME, FavouriteKind.MANGA -> posterColumnWidth
        FavouriteKind.CHARACTER, FavouriteKind.STAFF -> PersonTileMinWidth
        FavouriteKind.STUDIO -> AniKansoTheme.sizes.minColumnWidth
    }

/** The studios are lines of text, which have enough room of their own. */
private val FavouriteKind.lineGap: Dp
    @Composable
    @ReadOnlyComposable
    get() =
        if (this == FavouriteKind.STUDIO) AniKansoTheme.spacing.extraSmall else AniKansoTheme.spacing.medium

private val FavouriteKind.label: StringResource
    get() = when (this) {
        FavouriteKind.ANIME -> Res.string.favourites_anime
        FavouriteKind.MANGA -> Res.string.favourites_manga
        FavouriteKind.CHARACTER -> Res.string.favourites_characters
        FavouriteKind.STAFF -> Res.string.favourites_staff
        FavouriteKind.STUDIO -> Res.string.favourites_studios
    }

private val FavouriteKind.emptyTitle: StringResource
    get() = when (this) {
        FavouriteKind.ANIME -> Res.string.favourites_no_anime
        FavouriteKind.MANGA -> Res.string.favourites_no_manga
        FavouriteKind.CHARACTER -> Res.string.favourites_no_characters
        FavouriteKind.STAFF -> Res.string.favourites_no_staff
        FavouriteKind.STUDIO -> Res.string.favourites_no_studios
    }
