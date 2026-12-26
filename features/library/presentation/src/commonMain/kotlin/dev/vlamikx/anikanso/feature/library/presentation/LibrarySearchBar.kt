// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.presentation

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.platform.testTag
import androidx.navigationevent.NavigationEventInfo
import androidx.navigationevent.compose.NavigationBackHandler
import androidx.navigationevent.compose.rememberNavigationEventState
import dev.vlamikx.anikanso.core.designsystem.component.FilterButton
import dev.vlamikx.anikanso.core.designsystem.component.FilterLabel
import dev.vlamikx.anikanso.core.designsystem.component.FilterRow
import dev.vlamikx.anikanso.core.designsystem.component.GenreAndTagOptions
import dev.vlamikx.anikanso.core.designsystem.component.GenreAndTagPicker
import dev.vlamikx.anikanso.core.designsystem.component.MultiChoiceFilter
import dev.vlamikx.anikanso.core.designsystem.component.Picks
import dev.vlamikx.anikanso.core.designsystem.component.SearchField
import dev.vlamikx.anikanso.core.designsystem.component.Tooltip
import dev.vlamikx.anikanso.core.designsystem.component.YearFilter
import dev.vlamikx.anikanso.core.designsystem.component.filterValue
import dev.vlamikx.anikanso.core.designsystem.icon.AppIcons
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.model.MediaStatus
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.formats
import dev.vlamikx.anikanso.core.resources.generated.resources.search
import dev.vlamikx.anikanso.core.ui.AppShortcuts
import dev.vlamikx.anikanso.core.ui.BackButton
import dev.vlamikx.anikanso.core.ui.KeyboardShortcutAction
import dev.vlamikx.anikanso.core.ui.media.label
import dev.vlamikx.anikanso.core.ui.withShortcut
import dev.vlamikx.anikanso.feature.library.domain.LibraryFilters
import dev.vlamikx.anikanso.feature.library.domain.StatusOrder
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.Res
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.filter_airing
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.filter_format
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.filter_genres
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.filter_status
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.search_anime
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.search_manga
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import org.jetbrains.compose.resources.stringResource
import dev.vlamikx.anikanso.core.resources.generated.resources.Res as SharedRes

/** Opens the search, as Ctrl+F does while this is shown. */
@Composable
internal fun SearchButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    KeyboardShortcutAction(AppShortcuts.Search, onClick)
    val label = stringResource(SharedRes.string.search)
    Tooltip(withShortcut(label, AppShortcuts.Search), modifier = modifier) {
        IconButton(onClick = onClick, modifier = Modifier.pointerHoverIcon(PointerIcon.Hand)) {
            Icon(AppIcons.Search.painter(), contentDescription = label)
        }
    }
}

/**
 * The field that searches the Library of the [type] by its [text], in the place of the top bar, over the chips that
 * filter it. Back closes it, which on the desktop is also Escape, and Ctrl+F returns to the field.
 */
@Composable
internal fun LibrarySearchBar(
    type: MediaType,
    search: LibrarySearchState,
    text: TextFieldState,
    onEvent: (LibrarySearchEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val close = { onEvent(LibrarySearchEvent.Closed) }
    NavigationBackHandler(rememberNavigationEventState(NavigationEventInfo.None), onBackCompleted = close)
    val field = remember { FocusRequester() }
    KeyboardShortcutAction(AppShortcuts.Search) { field.requestFocus() }
    val currentOnEvent by rememberUpdatedState(onEvent)
    LaunchedEffect(text) {
        snapshotFlow { text.text.toString() }.collect { currentOnEvent(LibrarySearchEvent.TextChanged(it)) }
    }
    Column(modifier) {
        SearchField(
            text = text,
            placeholder = stringResource(
                if (type ==
                    MediaType.MANGA
                ) {
                    Res.string.search_manga
                } else {
                    Res.string.search_anime
                },
            ),
            // It has searched already.
            onSearch = {},
            backButton = { BackButton(onClick = close) },
            fieldModifier = Modifier.focusRequester(field).testTag(TestTags.SEARCH_FIELD),
            focusOnOpen = true,
        )
        LibraryFilterRow(type, search, onPick = { onEvent(LibrarySearchEvent.FiltersPicked(it)) })
    }
}

/** What the search is filtered by, one chip each. */
@Composable
private fun LibraryFilterRow(type: MediaType, search: LibrarySearchState, onPick: (LibraryFilters) -> Unit) {
    val filters = search.filters
    FilterRow(
        onClear = if (filters.isEmpty) null else ({ onPick(LibraryFilters()) }),
        contentPadding = PaddingValues(
            horizontal = AniKansoTheme.spacing.medium,
            vertical = AniKansoTheme.spacing.small,
        ),
    ) {
        MultiChoiceFilter(
            filter = FilterLabel(
                AppIcons.Watching,
                stringResource(Res.string.filter_status),
                filterValue(StatusOrder.filter { it in filters.statuses }) { stringResource(it.label(type)) },
            ),
            options = Statuses,
            selected = filters.statuses,
            onApply = { onPick(filters.copy(statuses = it)) },
            label = { stringResource(it.label(type)) },
        )
        MultiChoiceFilter(
            filter = FilterLabel(
                AppIcons.Format,
                stringResource(Res.string.filter_format),
                filterValue(type.formats.filter { it in filters.formats }) { stringResource(it.label) },
            ),
            options = type.formats.toImmutableList(),
            selected = filters.formats,
            onApply = { onPick(filters.copy(formats = it)) },
            label = { stringResource(it.label) },
        )
        MultiChoiceFilter(
            filter = FilterLabel(
                AppIcons.ReleaseStatus,
                stringResource(Res.string.filter_airing),
                filterValue(AiringStatuses.filter { it in filters.airing }) { stringResource(it.label) },
            ),
            options = AiringStatuses,
            selected = filters.airing,
            onApply = { onPick(filters.copy(airing = it)) },
            label = { stringResource(it.label) },
        )
        GenreFilter(search, onPick)
        YearFilter(
            from = filters.fromYear,
            to = filters.toYear,
            newest = search.newestYear,
            onApply = { from, to -> onPick(filters.copy(fromYear = from, toYear = to)) },
        )
    }
}

/** The genres that a title must have, and those it must not, from a picker of the ones that the Library has. */
@Composable
private fun GenreFilter(search: LibrarySearchState, onPick: (LibraryFilters) -> Unit) {
    // Still open once the device has been turned.
    var isOpen by rememberSaveable { mutableStateOf(false) }
    val filters = search.filters
    val picks = Picks(filters.genres, filters.excludedGenres)
    FilterButton(
        filter = FilterLabel(AppIcons.GenresAndTags, stringResource(Res.string.filter_genres), filterValue(picks)),
        onClick = { isOpen = true },
        enabled = search.genres.isNotEmpty() || !picks.isEmpty,
    )
    if (isOpen) {
        GenreAndTagPicker(
            options = GenreAndTagOptions(search.genres, tags = persistentListOf()),
            genres = picks,
            tags = Picks(),
            hasTags = false,
            onClose = { picked, _ ->
                isOpen = false
                if (picked != picks) onPick(filters.copy(genres = picked.included, excludedGenres = picked.excluded))
            },
        )
    }
}

private val Statuses = StatusOrder.toImmutableList()

/** The ones that something new may come of first. */
private val AiringStatuses = persistentListOf(
    MediaStatus.RELEASING,
    MediaStatus.FINISHED,
    MediaStatus.NOT_YET_RELEASED,
    MediaStatus.HIATUS,
    MediaStatus.CANCELLED,
)
