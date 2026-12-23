// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.discover.presentation

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fitInside
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.plus
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.WindowInsetsRulers
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.paging.LoadState
import androidx.paging.LoadStates
import androidx.paging.PagingData
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.designsystem.component.ChoiceChips
import dev.vlamikx.anikanso.core.designsystem.component.RefreshBox
import dev.vlamikx.anikanso.core.designsystem.component.ScreenScaffold
import dev.vlamikx.anikanso.core.designsystem.component.SearchField
import dev.vlamikx.anikanso.core.designsystem.component.StateMessage
import dev.vlamikx.anikanso.core.designsystem.icon.AppIcons
import dev.vlamikx.anikanso.core.designsystem.preview.AniKansoPreview
import dev.vlamikx.anikanso.core.designsystem.preview.FormFactorPreviews
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.model.ListLayout
import dev.vlamikx.anikanso.core.model.PersonCard
import dev.vlamikx.anikanso.core.model.PersonImage
import dev.vlamikx.anikanso.core.model.PersonKind
import dev.vlamikx.anikanso.core.model.PersonName
import dev.vlamikx.anikanso.core.model.SearchType
import dev.vlamikx.anikanso.core.model.StaffNameLanguage
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.core.resources.generated.resources.type_anime
import dev.vlamikx.anikanso.core.resources.generated.resources.type_manga
import dev.vlamikx.anikanso.core.ui.AppShortcuts
import dev.vlamikx.anikanso.core.ui.BackButton
import dev.vlamikx.anikanso.core.ui.KeyboardShortcutAction
import dev.vlamikx.anikanso.core.ui.LocalAniListCountdown
import dev.vlamikx.anikanso.feature.discover.domain.SearchResult
import dev.vlamikx.anikanso.feature.discover.presentation.generated.resources.Res
import dev.vlamikx.anikanso.feature.discover.presentation.generated.resources.no_results
import dev.vlamikx.anikanso.feature.discover.presentation.generated.resources.search_hint
import dev.vlamikx.anikanso.feature.discover.presentation.generated.resources.search_hint_line
import dev.vlamikx.anikanso.feature.discover.presentation.generated.resources.search_placeholder
import dev.vlamikx.anikanso.feature.discover.presentation.generated.resources.type_characters
import dev.vlamikx.anikanso.feature.discover.presentation.generated.resources.type_staff
import dev.vlamikx.anikanso.feature.discover.presentation.generated.resources.type_studios
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.flowOf
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Duration.Companion.seconds
import dev.vlamikx.anikanso.core.resources.generated.resources.Res as SharedRes

/**
 * One field that finds anime, manga, characters, staff and studios as someone types, and the chips that pick which of
 * them. Pulling down or Ctrl+R searches again.
 */
@Composable
internal fun SearchScreen(
    results: LazyPagingItems<SearchResult>,
    state: SearchState,
    onEvent: (SearchEvent) -> Unit,
    modifier: Modifier = Modifier,
    text: TextFieldState = rememberTextFieldState(),
    snackbarHost: @Composable () -> Unit = {},
) {
    ReportText(text, onChange = { onEvent(SearchEvent.TextChanged(it)) })
    ScreenScaffold(
        modifier = modifier.testTag(TestTags.SEARCH_SCREEN),
        topBar = {
            SearchField(
                text = text,
                placeholder = stringResource(Res.string.search_placeholder),
                onSearch = { onEvent(SearchEvent.Submitted(text.text.toString())) },
                backButton = { BackButton(onClick = { onEvent(SearchEvent.BackClicked) }) },
                fieldModifier = Modifier.testTag(TestTags.SEARCH_FIELD),
                focusOnOpen = true,
            )
        },
        snackbarHost = snackbarHost,
    ) { contentPadding ->
        val direction = LocalLayoutDirection.current
        val sides = PaddingValues(
            start = contentPadding.calculateStartPadding(direction),
            end = contentPadding.calculateEndPadding(direction),
        )
        // Above the on-screen keyboard, which is there from the start.
        Column(Modifier.fillMaxSize().fitInside(WindowInsetsRulers.Ime.current)) {
            ChoiceChips(
                options = SearchTypes,
                selected = state.type,
                onSelect = { onEvent(SearchEvent.TypePicked(it)) },
                label = { stringResource(it.word) },
                contentPadding = sides + PaddingValues(
                    horizontal = AniKansoTheme.spacing.medium,
                    vertical = AniKansoTheme.spacing.small,
                ),
            )
            if (state.query.isEmpty()) {
                StateMessage(
                    icon = AppIcons.Search,
                    title = stringResource(Res.string.search_hint),
                    modifier = Modifier.padding(contentPadding),
                    line = stringResource(Res.string.search_hint_line),
                )
            } else {
                // Another search starts at its top.
                key(state.type, state.query) { Results(results, state, onEvent, contentPadding) }
            }
        }
    }
}

@Composable
private fun Results(
    results: LazyPagingItems<SearchResult>,
    state: SearchState,
    onEvent: (SearchEvent) -> Unit,
    contentPadding: PaddingValues,
) {
    // With no results the screen itself says that it loads, or why it can't, so there is no refresh to follow.
    val refresh = { if (results.itemCount > 0) onEvent(SearchEvent.Refresh) else results.refresh() }
    KeyboardShortcutAction(AppShortcuts.Refresh, refresh)
    RefreshBox(state.refreshing, onRefresh = refresh, modifier = Modifier.fillMaxSize()) {
        // Drawn in the wrong layout first, the list would jump.
        val look = state.look ?: return@RefreshBox
        val spacing = AniKansoTheme.spacing
        val gridPadding = contentPadding +
            PaddingValues(start = spacing.medium, top = spacing.small, end = spacing.medium, bottom = spacing.medium)
        when (val content = results.loadState.toContent(results.itemCount)) {
            PagedContent.Loading -> LoadingResults(state.type, look, gridPadding)

            is PagedContent.Failed -> FailedList(content.failure, results::refresh, contentPadding)

            // In a list, so that it can be pulled down too.
            PagedContent.Empty -> LazyColumn(Modifier.fillMaxSize(), contentPadding = contentPadding) {
                item {
                    StateMessage(AppIcons.Search, stringResource(Res.string.no_results), Modifier.fillParentMaxSize())
                }
            }

            is PagedContent.Items -> ResultGrid(results, look, content.end, gridPadding)
        }
    }
}

/** Tells [onChange] the text of the field, now and each time it changes. */
@Composable
private fun ReportText(text: TextFieldState, onChange: (String) -> Unit) {
    val currentOnChange by rememberUpdatedState(onChange)
    LaunchedEffect(text) {
        snapshotFlow { text.text.toString() }.collect { currentOnChange(it) }
    }
}

private val SearchTypes = SearchType.entries.toImmutableList()

private val SearchType.word: StringResource
    get() = when (this) {
        SearchType.ANIME -> SharedRes.string.type_anime
        SearchType.MANGA -> SharedRes.string.type_manga
        SearchType.CHARACTERS -> Res.string.type_characters
        SearchType.STAFF -> Res.string.type_staff
        SearchType.STUDIOS -> Res.string.type_studios
    }

@FormFactorPreviews
@Composable
internal fun SearchHintPreview() {
    SearchPreview(SearchType.ANIME, query = "")
}

@FormFactorPreviews
@Composable
internal fun SearchMediaPreview() {
    SearchPreview(
        SearchType.ANIME,
        query = "harbour",
        PreviewMedia.mapIndexed { index, media -> SearchResult.Media(index, media) },
    )
}

@FormFactorPreviews
@Composable
internal fun SearchPeoplePreview() {
    val people = PreviewNames.mapIndexed { index, (first, last) ->
        val image = PersonImage(medium = "https://example.com/$index.png", large = null).takeIf { index % 3 != 2 }
        val name = PersonName(first = first, last = last)
        SearchResult.Person(index, PersonCard(PersonKind.STAFF, index, name, image))
    }
    SearchPreview(SearchType.STAFF, query = "na", people)
}

@FormFactorPreviews
@Composable
internal fun SearchStudiosPreview() {
    val studios = listOf("Studio Paperlantern", "Studio Yanagi & Co.", "Halfmoon Studio").mapIndexed { index, name ->
        SearchResult.Person(index, PersonCard(PersonKind.STUDIO, index, PersonName(full = name)))
    }
    SearchPreview(SearchType.STUDIOS, query = "studio", studios)
}

@FormFactorPreviews
@Composable
internal fun SearchEmptyPreview() {
    SearchPreview(
        SearchType.CHARACTERS,
        query = "zzzz",
        append = LoadState.NotLoading(endOfPaginationReached = true),
    )
}

@FormFactorPreviews
@Composable
internal fun SearchLoadingPreview() {
    SearchPreview(SearchType.CHARACTERS, query = "minato", refresh = LoadState.Loading)
}

@FormFactorPreviews
@Composable
internal fun SearchWaitingPreview() {
    CompositionLocalProvider(LocalAniListCountdown provides flowOf(42.seconds)) {
        SearchPreview(SearchType.ANIME, query = "harbour", refresh = LoadState.Loading)
    }
}

@FormFactorPreviews
@Composable
internal fun SearchOfflinePreview() {
    SearchPreview(SearchType.ANIME, query = "harbour", refresh = LoadState.Error(AppError.Network()))
}

@Composable
private fun SearchPreview(
    type: SearchType,
    query: String,
    results: List<SearchResult> = emptyList(),
    refresh: LoadState = Idle,
    append: LoadState = Idle,
) {
    val pages = remember { flowOf(PagingData.from(results, LoadStates(refresh, prepend = Idle, append))) }
    val look = SearchLook(ListLayout.Standard, TitleLanguage.ROMAJI, StaffNameLanguage.ROMAJI_WESTERN)
    AniKansoPreview {
        SearchScreen(
            results = pages.collectAsLazyPagingItems(),
            state = SearchState(type, query, look),
            onEvent = {},
            text = rememberTextFieldState(query),
        )
    }
}

private val Idle = LoadState.NotLoading(endOfPaginationReached = false)

private val PreviewNames = listOf(
    "Minato" to "Shiosaki",
    "Isolde" to "Quillfeather-Montgomery of the Lighthouse",
    "Nagimaru" to null,
    "Hana" to "Amayado",
    "Chihiro" to "Umenokoji",
    "Natsu" to "Tsubamezaki",
    "Kana" to "Kitte",
    "Eleanor" to "Thwaite",
)
