// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.credits.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.plus
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import androidx.paging.compose.LazyPagingItems
import dev.vlamikx.anikanso.core.designsystem.component.AdaptiveGrid
import dev.vlamikx.anikanso.core.designsystem.component.PictureViewer
import dev.vlamikx.anikanso.core.designsystem.component.RefreshBox
import dev.vlamikx.anikanso.core.designsystem.component.ScreenScaffold
import dev.vlamikx.anikanso.core.designsystem.motion.Swapping
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.model.PersonKind
import dev.vlamikx.anikanso.core.model.nameIn
import dev.vlamikx.anikanso.core.ui.AppShortcuts
import dev.vlamikx.anikanso.core.ui.BackButton
import dev.vlamikx.anikanso.core.ui.BarTitle
import dev.vlamikx.anikanso.core.ui.KeyboardShortcutAction
import dev.vlamikx.anikanso.core.ui.LocalAniListCountdown
import dev.vlamikx.anikanso.core.ui.ShareButton
import dev.vlamikx.anikanso.core.ui.media.label
import dev.vlamikx.anikanso.core.ui.media.portrait
import dev.vlamikx.anikanso.core.ui.media.posterColumnWidth
import dev.vlamikx.anikanso.core.ui.onBottom
import dev.vlamikx.anikanso.core.ui.withoutMargins
import dev.vlamikx.anikanso.feature.credits.domain.PersonMedia
import dev.vlamikx.anikanso.feature.credits.domain.PlayedCharacter
import dev.vlamikx.anikanso.feature.credits.presentation.generated.resources.Res
import dev.vlamikx.anikanso.feature.credits.presentation.generated.resources.portrait_of
import dev.vlamikx.anikanso.feature.credits.presentation.generated.resources.tab_characters
import dev.vlamikx.anikanso.feature.credits.presentation.generated.resources.tab_info
import dev.vlamikx.anikanso.feature.credits.presentation.generated.resources.tab_media
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource

/** What Paging loads for the page. Only a staff member has [characters]. */
@Stable
internal class PersonLists(val media: LazyPagingItems<PersonMedia>, val characters: LazyPagingItems<PlayedCharacter>)

/**
 * The page of a character, a staff member or a studio: who they are, and under tabs what AniList knows of them and their
 * [lists]. Of a studio there are only the titles, without a tab. Pulling down or Ctrl+R fetches it again. The button at
 * the top shares the link when the device [can][canShare], and copies it otherwise.
 */
@Composable
internal fun PersonScreen(
    lists: PersonLists,
    state: PersonState,
    onEvent: (PersonEvent) -> Unit,
    modifier: Modifier = Modifier,
    canShare: Boolean = true,
) {
    KeyboardShortcutAction(AppShortcuts.Refresh) { onEvent(PersonEvent.Refresh) }
    if (!state.isRead) {
        Box(modifier.fillMaxSize())
        return
    }
    OpenedPortrait(state, onClose = { onEvent(PersonEvent.PortraitClosed) })
    val grid = rememberLazyGridState()
    val scroll = rememberSaveable(saver = PageScroll.saver(grid)) { PageScroll(grid) }
    ScreenScaffold(
        modifier = modifier.testTag(state.kind.screenTag),
        topBar = { PersonBar(state, scroll, onEvent, canShare) },
    ) { contentPadding ->
        Swapping(
            state = state,
            modifier = Modifier.fillMaxSize(),
            contentKey = { if (it.missingWhole == null) "page" else "missing" },
        ) { shown ->
            val reason = shown.missingWhole
            if (reason == null) {
                RefreshBox(shown.refreshing, { onEvent(PersonEvent.Refresh) }, Modifier.fillMaxSize()) {
                    PageGrid(lists, shown, scroll, onEvent, contentPadding)
                }
            } else {
                MissingMessage(reason, onEvent, Modifier.fillMaxSize().padding(contentPadding))
            }
        }
    }
}

/** Why there is not even a name to show. */
private val PersonState.missingWhole: Missing? get() = missing.takeIf { person == null }

private val PersonKind.screenTag: String
    get() = when (this) {
        PersonKind.CHARACTER -> TestTags.CHARACTER_SCREEN
        PersonKind.STAFF -> TestTags.STAFF_SCREEN
        PersonKind.STUDIO -> TestTags.STUDIO_SCREEN
    }

/** A tap on the bar goes back to the top. */
// `TopAppBar` is experimental in Material 3. Every opt-in is allowed where an API needs it (ADR-0014).
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PersonBar(state: PersonState, scroll: PageScroll, onEvent: (PersonEvent) -> Unit, canShare: Boolean) {
    val scope = rememberCoroutineScope()
    TopAppBar(
        title = { BarTitle(state.person?.nameIn(state.nameLanguage).orEmpty(), isVisible = scroll.showsTitle) },
        modifier = Modifier
            .onBottom { scroll.barBottom = it }
            .pointerInput(scroll) { detectTapGestures { scope.launch { scroll.grid.animateScrollToItem(0) } } },
        navigationIcon = { BackButton(onClick = { onEvent(PersonEvent.BackClicked) }) },
        actions = { ShareButton(onClick = { onEvent(PersonEvent.ShareClicked) }, canShare) },
    )
}

/**
 * All of the page is one grid, so that the wheel scrolls it from beside it too, and only the posters on screen are
 * drawn. Everything but a poster takes the whole width.
 */
@Composable
private fun PageGrid(
    lists: PersonLists,
    state: PersonState,
    scroll: PageScroll,
    onEvent: (PersonEvent) -> Unit,
    contentPadding: PaddingValues,
) {
    val margin = AniKansoTheme.spacing.medium
    SideEffect { scroll.onComposed(state.tab) }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val beside = ((maxWidth - AniKansoTheme.sizes.maxContentWidth) / 2).coerceAtLeast(0.dp) + margin
        val wait by LocalAniListCountdown.current.collectAsState(initial = null)
        val tab = TabContext(state, isWaiting = wait != null, onEvent)
        AdaptiveGrid(
            modifier = Modifier.fillMaxSize(),
            minColumnWidth = posterColumnWidth,
            state = scroll.grid,
            contentPadding = contentPadding + PaddingValues(start = beside, end = beside, bottom = margin),
        ) {
            item(key = "header", span = { GridItemSpan(maxLineSpan) }) {
                PersonHeader(state, onEvent, Modifier, onNameBottom = { bottom -> scroll.nameBottom = bottom })
            }
            if (state.tabs.isNotEmpty()) {
                stickyHeader(key = "tabs") {
                    Tabs(
                        state = state,
                        onPick = { tab -> onEvent(PersonEvent.TabPicked(tab)) },
                        modifier = Modifier.withoutMargins(margin).inViewWhilePinned { scroll.headerIsGone },
                    )
                }
            }
            when (state.tab) {
                PersonTab.Info -> infoTab(tab)
                PersonTab.Media -> mediaTab(lists.media, tab)
                PersonTab.Characters -> charactersTab(lists.characters, tab)
            }
        }
    }
}

/** Large words don't fit in a third of a phone: the tabs scroll sideways then. */
// `PrimaryTabRow` is experimental in Material 3. Every opt-in is allowed where an API needs it (ADR-0014).
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TabRow(selected: Int, color: Color, tabs: @Composable () -> Unit) {
    if (LocalDensity.current.fontScale >= LARGE_TEXT) {
        PrimaryScrollableTabRow(selected, containerColor = color, edgePadding = 0.dp, tabs = tabs)
    } else {
        PrimaryTabRow(selected, containerColor = color, tabs = tabs)
    }
}

/** That of the characters fades in once there are some, and the others make room for it. */
@Composable
private fun Tabs(state: PersonState, onPick: (PersonTab) -> Unit, modifier: Modifier = Modifier) {
    // What scrolls under the tabs mustn't show through.
    val color = MaterialTheme.colorScheme.background
    Swapping(state, modifier.background(color), contentKey = { it.tabs.size.toString() }) { shown ->
        TabRow(shown.tabs.indexOf(shown.tab), color) {
            shown.tabs.forEach { tab ->
                val (label, tag) = when (tab) {
                    PersonTab.Info -> Res.string.tab_info to TestTags.INFO_TAB
                    PersonTab.Media -> Res.string.tab_media to TestTags.MEDIA_TAB
                    PersonTab.Characters -> Res.string.tab_characters to TestTags.CHARACTERS_TAB
                }
                Tab(
                    selected = tab == shown.tab,
                    onClick = { onPick(tab) },
                    modifier = Modifier.testTag(tag).pointerHoverIcon(PointerIcon.Hand),
                    text = { Text(stringResource(label)) },
                    unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** The portrait over the page, while it is open. */
@Composable
private fun OpenedPortrait(state: PersonState, onClose: () -> Unit) {
    val person = state.person ?: return
    if (!state.unfolded.portrait) return
    val name = stringResource(Res.string.portrait_of, person.nameIn(state.nameLanguage))
    PictureViewer(person.portrait(), name, onClose)
}
