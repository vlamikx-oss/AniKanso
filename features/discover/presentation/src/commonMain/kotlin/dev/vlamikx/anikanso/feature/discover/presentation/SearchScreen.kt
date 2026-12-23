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
import dev.vlamikx.anikanso.core.designsystem.component.ScreenScaffold
import dev.vlamikx.anikanso.core.designsystem.component.SearchField
import dev.vlamikx.anikanso.core.designsystem.component.StateMessage
import dev.vlamikx.anikanso.core.designsystem.icon.AppIcons
import dev.vlamikx.anikanso.core.designsystem.preview.AniKansoPreview
import dev.vlamikx.anikanso.core.designsystem.preview.FormFactorPreviews
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.model.ListLayout
import dev.vlamikx.anikanso.core.model.MediaFormat
import dev.vlamikx.anikanso.core.model.PersonCard
import dev.vlamikx.anikanso.core.model.PersonImage
import dev.vlamikx.anikanso.core.model.PersonKind
import dev.vlamikx.anikanso.core.model.PersonName
import dev.vlamikx.anikanso.core.model.SearchType
import dev.vlamikx.anikanso.core.model.StaffNameLanguage
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.core.resources.generated.resources.type_anime
import dev.vlamikx.anikanso.core.resources.generated.resources.type_manga
import dev.vlamikx.anikanso.core.ui.BackButton
import dev.vlamikx.anikanso.core.ui.LocalAniListCountdown
import dev.vlamikx.anikanso.feature.discover.domain.SearchFilters
import dev.vlamikx.anikanso.feature.discover.domain.SearchResult
import dev.vlamikx.anikanso.feature.discover.domain.mediaType
import dev.vlamikx.anikanso.feature.discover.presentation.generated.resources.Res
import dev.vlamikx.anikanso.feature.discover.presentation.generated.resources.search_hint
import dev.vlamikx.anikanso.feature.discover.presentation.generated.resources.search_hint_line
import dev.vlamikx.anikanso.feature.discover.presentation.generated.resources.search_hint_line_filters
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
 * One field that finds anime, manga, characters, staff and studios as someone types, the chips that pick which of them,
 * and what filters and sorts anime and manga. Pulling down or Ctrl+R searches again. With [focusField] it opens in the
 * field.
 */
@Composable
internal fun SearchScreen(
    results: LazyPagingItems<SearchResult>,
    state: SearchState,
    onEvent: (SearchEvent) -> Unit,
    modifier: Modifier = Modifier,
    text: TextFieldState = rememberTextFieldState(),
    focusField: Boolean = true,
    snackbarHost: @Composable () -> Unit = {},
) {
    ReportText(text, onChange = { onEvent(SearchEvent.TextChanged(it)) })
    ScreenScaffold(
        // Above the on-screen keyboard, which is there from the start. So are the snackbars.
        modifier = modifier.fitInside(WindowInsetsRulers.Ime.current).testTag(TestTags.SEARCH_SCREEN),
        topBar = {
            SearchField(
                text = text,
                placeholder = stringResource(Res.string.search_placeholder),
                onSearch = { onEvent(SearchEvent.Submitted(text.text.toString())) },
                backButton = { BackButton(onClick = { onEvent(SearchEvent.BackClicked) }) },
                fieldModifier = Modifier.testTag(TestTags.SEARCH_FIELD),
                focusOnOpen = focusField,
            )
        },
        snackbarHost = snackbarHost,
    ) { contentPadding ->
        val direction = LocalLayoutDirection.current
        val sides = PaddingValues(
            start = contentPadding.calculateStartPadding(direction),
            end = contentPadding.calculateEndPadding(direction),
        )
        Column(Modifier.fillMaxSize()) {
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
            state.type.mediaType?.let { type ->
                SearchFilterRow(
                    type = type,
                    state = state,
                    onEvent = onEvent,
                    contentPadding = sides + PaddingValues(horizontal = AniKansoTheme.spacing.medium),
                )
            }
            val request = state.request
            if (request == null) {
                StateMessage(
                    icon = AppIcons.Search,
                    title = stringResource(Res.string.search_hint),
                    modifier = Modifier.padding(contentPadding),
                    line = stringResource(
                        if (state.type.mediaType == null) {
                            Res.string.search_hint_line
                        } else {
                            Res.string.search_hint_line_filters
                        },
                    ),
                )
            } else {
                // Another search starts at its top.
                key(request) { Results(results, state, onEvent, contentPadding) }
            }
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

/** Without a query: the filters alone find these. */
@FormFactorPreviews
@Composable
internal fun SearchFilteredPreview() {
    SearchPreview(
        SearchType.ANIME,
        query = "",
        PreviewMedia.mapIndexed { index, media -> SearchResult.Media(index, media) },
        filters = PreviewFilters,
    )
}

@FormFactorPreviews
@Composable
internal fun SearchFilteredEmptyPreview() {
    SearchPreview(
        SearchType.ANIME,
        query = "zzzz",
        append = LoadState.NotLoading(endOfPaginationReached = true),
        filters = PreviewFilters,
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
    filters: SearchFilters = SearchFilters(),
) {
    val pages = remember { flowOf(PagingData.from(results, LoadStates(refresh, prepend = Idle, append))) }
    val look = SearchLook(ListLayout.Standard, TitleLanguage.ROMAJI, StaffNameLanguage.ROMAJI_WESTERN)
    AniKansoPreview {
        SearchScreen(
            results = pages.collectAsLazyPagingItems(),
            state = SearchState(type, newestYear = 2027, query, filters, look = look),
            onEvent = {},
            text = rememberTextFieldState(query),
        )
    }
}

private val PreviewFilters =
    SearchFilters(formats = setOf(MediaFormat.TV), fromYear = 2010, toYear = 2019, genres = setOf("Slice of Life"))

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
