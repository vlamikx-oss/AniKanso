// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.media.presentation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.plus
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.itemKey
import dev.vlamikx.anikanso.core.designsystem.component.AdaptiveGrid
import dev.vlamikx.anikanso.core.designsystem.component.ClickableSurface
import dev.vlamikx.anikanso.core.designsystem.component.RefreshBox
import dev.vlamikx.anikanso.core.designsystem.component.ScreenScaffold
import dev.vlamikx.anikanso.core.designsystem.component.StateMessage
import dev.vlamikx.anikanso.core.designsystem.icon.AppIcons
import dev.vlamikx.anikanso.core.designsystem.motion.Swapping
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.designsystem.theme.CoverTheme
import dev.vlamikx.anikanso.core.model.PersonCard
import dev.vlamikx.anikanso.core.model.VoiceActorLanguage
import dev.vlamikx.anikanso.core.ui.AppShortcuts
import dev.vlamikx.anikanso.core.ui.BackButton
import dev.vlamikx.anikanso.core.ui.KeyboardShortcutAction
import dev.vlamikx.anikanso.core.ui.media.MediaPoster
import dev.vlamikx.anikanso.core.ui.media.MediaPosterPlaceholder
import dev.vlamikx.anikanso.core.ui.media.PersonItem
import dev.vlamikx.anikanso.core.ui.media.PersonItemGap
import dev.vlamikx.anikanso.core.ui.media.PersonItemPlaceholder
import dev.vlamikx.anikanso.core.ui.media.coverColor
import dev.vlamikx.anikanso.core.ui.media.editEntry
import dev.vlamikx.anikanso.core.ui.media.label
import dev.vlamikx.anikanso.core.ui.media.posterColumnWidth
import dev.vlamikx.anikanso.core.ui.paging.FailedList
import dev.vlamikx.anikanso.core.ui.paging.ListEnd
import dev.vlamikx.anikanso.core.ui.paging.LoadingGrid
import dev.vlamikx.anikanso.core.ui.paging.PagedContent
import dev.vlamikx.anikanso.core.ui.paging.listEnd
import dev.vlamikx.anikanso.core.ui.paging.toContent
import dev.vlamikx.anikanso.feature.media.domain.MediaListContext
import dev.vlamikx.anikanso.feature.media.domain.MediaListItem
import dev.vlamikx.anikanso.feature.media.domain.MediaListKind
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.Res
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.adult_hidden
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.list_empty
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.voice_actors_speak
import kotlinx.collections.immutable.toImmutableList
import org.jetbrains.compose.resources.stringResource

/**
 * All of a title's characters, staff, relations or Recommendations, in the colours of its cover, like the page it was
 * opened from. Pulling down or Ctrl+R fetches the list again from its start.
 */
@Composable
internal fun MediaListScreen(
    items: LazyPagingItems<MediaListItem>,
    state: MediaListState,
    onEvent: (MediaListEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    // Drawn before the colours are known, the list would change them at once.
    val context = state.context
    if (context == null) {
        Box(modifier.fillMaxSize())
        return
    }
    CoverTheme(context.media?.coverColor()) {
        ScreenScaffold(
            modifier = modifier.testTag(TestTags.LIST_SCREEN),
            topBar = { ListBar(state, onEvent) },
        ) { contentPadding ->
            if (context.isHidden) {
                StateMessage(AppIcons.Hide, stringResource(Res.string.adult_hidden), Modifier.padding(contentPadding))
            } else {
                ListContent(items, state, context, onEvent, contentPadding)
            }
        }
    }
}

// `TopAppBar` is experimental in Material 3. Every opt-in is allowed where an API needs it (ADR-0014).
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ListBar(state: MediaListState, onEvent: (MediaListEvent) -> Unit) {
    Column {
        TopAppBar(
            title = { Text(stringResource(state.kind.title)) },
            navigationIcon = { BackButton(onClick = { onEvent(MediaListEvent.BackClicked) }) },
        )
        if (state.hasVoiceActors && state.context?.isHidden != true) {
            state.voiceActors?.let { VoiceActorsLine(it, onClick = { onEvent(MediaListEvent.VoiceActorsClicked) }) }
        }
    }
}

/** Which language the voice actors speak, and the way to the Setting of it. */
// The bar's defaults are experimental in Material 3. Every opt-in is allowed where an API needs it (ADR-0014).
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VoiceActorsLine(language: VoiceActorLanguage, onClick: () -> Unit) {
    // As the bar above.
    val sides = TopAppBarDefaults.windowInsets.only(WindowInsetsSides.Horizontal)
    ClickableSurface(onClick, Modifier.fillMaxWidth().windowInsetsPadding(sides)) {
        Box(
            Modifier.heightIn(min = LocalMinimumInteractiveComponentSize.current),
            contentAlignment = Alignment.CenterStart,
        ) {
            Text(
                text = stringResource(Res.string.voice_actors_speak, stringResource(language.label)),
                modifier = Modifier.padding(
                    horizontal = AniKansoTheme.spacing.medium,
                    vertical = AniKansoTheme.spacing.small,
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }
}

@Composable
private fun ListContent(
    items: LazyPagingItems<MediaListItem>,
    state: MediaListState,
    context: MediaListContext,
    onEvent: (MediaListEvent) -> Unit,
    contentPadding: PaddingValues,
) {
    // With no items the screen itself says that it loads, or why it can't, so there is no refresh to follow.
    val refresh = { if (items.itemCount > 0) onEvent(MediaListEvent.Refresh) else items.refresh() }
    KeyboardShortcutAction(AppShortcuts.Refresh, refresh)
    RefreshBox(state.refreshing, onRefresh = refresh, modifier = Modifier.fillMaxSize()) {
        val grid = state.grid(contentPadding)
        Swapping(items.loadState.toContent(items.itemCount), modifier = Modifier.fillMaxSize()) {
            when (it) {
                PagedContent.Loading -> LoadingGrid(grid.padding, grid.minColumnWidth, lineGap = grid.lineGap) {
                    ItemPlaceholder(state)
                }

                is PagedContent.Failed -> FailedList(it.failure, items::refresh, contentPadding)

                PagedContent.Empty -> EmptyList(contentPadding)

                is PagedContent.Items -> Items(items, it.end, grid) { item -> Item(item, state, context, onEvent) }
            }
        }
    }
}

/** How the items are laid out: people on low cards, two beside each other in a wide window, and titles as posters. */
private class ListGrid(val minColumnWidth: Dp, val lineGap: Dp, val padding: PaddingValues)

@Composable
private fun MediaListState.grid(contentPadding: PaddingValues): ListGrid {
    val margin = AniKansoTheme.spacing.medium
    // The line about the voice actors already keeps its distance.
    val top = if (hasVoiceActors) 0.dp else margin
    val padding = contentPadding + PaddingValues(start = margin, top = top, end = margin, bottom = margin)
    return when (kind) {
        MediaListKind.CHARACTERS, MediaListKind.STAFF ->
            ListGrid(AniKansoTheme.sizes.minColumnWidth, PersonItemGap, padding)

        MediaListKind.RELATIONS, MediaListKind.RECOMMENDATIONS -> ListGrid(posterColumnWidth, margin, padding)
    }
}

@Composable
private fun Items(
    items: LazyPagingItems<MediaListItem>,
    end: ListEnd,
    grid: ListGrid,
    item: @Composable (MediaListItem) -> Unit,
) {
    AdaptiveGrid(
        modifier = Modifier.fillMaxSize(),
        minColumnWidth = grid.minColumnWidth,
        contentPadding = grid.padding,
        lineGap = grid.lineGap,
    ) {
        // By place and not by id: someone with two roles is in the list twice.
        items(items.itemCount, key = items.itemKey { it.position }) { index -> items[index]?.let { item(it) } }
        listEnd(end, onRetry = items::retry)
    }
}

@Composable
private fun Item(
    item: MediaListItem,
    state: MediaListState,
    context: MediaListContext,
    onEvent: (MediaListEvent) -> Unit,
) {
    val modifier = Modifier.testTag(TestTags.LIST_ITEM)
    val open = { person: PersonCard -> onEvent(MediaListEvent.PersonClicked(person.kind, person.id)) }
    when (item) {
        is MediaListItem.Character -> PersonItem(
            person = item.character.character,
            nameLanguage = context.nameLanguage,
            role = item.character.role?.let { stringResource(it.label) },
            modifier = modifier,
            voiceActor = item.character.voiceActor,
            voiceActorLanguage = state.voiceActors?.let { stringResource(it.label) },
            onClick = { open(item.character.character) },
            onVoiceActorClick = { item.character.voiceActor?.let(open) },
        )

        is MediaListItem.Staff -> PersonItem(
            person = item.staff.person,
            nameLanguage = context.nameLanguage,
            role = item.staff.role,
            modifier = modifier,
            onClick = { open(item.staff.person) },
        )

        is MediaListItem.Title -> {
            val edit = editEntry(state.canEdit) { onEvent(MediaListEvent.EditEntryClicked(item.media.id)) }
            MediaPoster(
                media = item.media,
                titleLanguage = context.titleLanguage,
                modifier = modifier,
                label = item.relation?.let { stringResource(it.label) },
                contextMenu = listOfNotNull(edit).toImmutableList(),
                longPress = edit,
                fillsWidth = true,
                onClick = { onEvent(MediaListEvent.TitleClicked(item.media.id)) },
            )
        }
    }
}

@Composable
private fun ItemPlaceholder(state: MediaListState) {
    when (state.kind) {
        MediaListKind.CHARACTERS -> PersonItemPlaceholder(hasVoiceActor = state.hasVoiceActors)
        MediaListKind.STAFF -> PersonItemPlaceholder(hasVoiceActor = false)
        MediaListKind.RELATIONS -> MediaPosterPlaceholder(hasLabel = true, fillsWidth = true)
        MediaListKind.RECOMMENDATIONS -> MediaPosterPlaceholder(fillsWidth = true)
    }
}

/** It is a list itself, so that it can be pulled down too. */
@Composable
private fun EmptyList(contentPadding: PaddingValues) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = contentPadding) {
        item { StateMessage(icon = null, stringResource(Res.string.list_empty), Modifier.fillParentMaxSize()) }
    }
}
