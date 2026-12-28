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
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.itemKey
import dev.vlamikx.anikanso.core.designsystem.component.AdaptiveGrid
import dev.vlamikx.anikanso.core.designsystem.component.PictureViewer
import dev.vlamikx.anikanso.core.designsystem.component.RefreshBox
import dev.vlamikx.anikanso.core.designsystem.component.ScreenScaffold
import dev.vlamikx.anikanso.core.designsystem.component.StateMessage
import dev.vlamikx.anikanso.core.designsystem.icon.AppIcons
import dev.vlamikx.anikanso.core.designsystem.motion.Swapping
import dev.vlamikx.anikanso.core.designsystem.motion.movingItem
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.model.nameIn
import dev.vlamikx.anikanso.core.resources.generated.resources.not_on_anilist
import dev.vlamikx.anikanso.core.ui.AppShortcuts
import dev.vlamikx.anikanso.core.ui.BackButton
import dev.vlamikx.anikanso.core.ui.BarTitle
import dev.vlamikx.anikanso.core.ui.KeyboardShortcutAction
import dev.vlamikx.anikanso.core.ui.LoadFailureMessage
import dev.vlamikx.anikanso.core.ui.LoadingMessage
import dev.vlamikx.anikanso.core.ui.LocalAniListCountdown
import dev.vlamikx.anikanso.core.ui.ShareButton
import dev.vlamikx.anikanso.core.ui.media.MediaPoster
import dev.vlamikx.anikanso.core.ui.media.MediaPosterPlaceholder
import dev.vlamikx.anikanso.core.ui.media.editEntry
import dev.vlamikx.anikanso.core.ui.media.label
import dev.vlamikx.anikanso.core.ui.media.portrait
import dev.vlamikx.anikanso.core.ui.media.posterColumnWidth
import dev.vlamikx.anikanso.core.ui.onBottom
import dev.vlamikx.anikanso.core.ui.paging.PagedContent
import dev.vlamikx.anikanso.core.ui.paging.listEnd
import dev.vlamikx.anikanso.core.ui.paging.toContent
import dev.vlamikx.anikanso.core.ui.withoutMargins
import dev.vlamikx.anikanso.feature.credits.domain.CharacterMedia
import dev.vlamikx.anikanso.feature.credits.presentation.generated.resources.Res
import dev.vlamikx.anikanso.feature.credits.presentation.generated.resources.media_empty
import dev.vlamikx.anikanso.feature.credits.presentation.generated.resources.portrait_of
import dev.vlamikx.anikanso.feature.credits.presentation.generated.resources.tab_info
import dev.vlamikx.anikanso.feature.credits.presentation.generated.resources.tab_media
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import dev.vlamikx.anikanso.core.resources.generated.resources.Res as SharedRes

/**
 * The page of a character: who they are, and under two tabs what AniList knows of them and the titles they are in, which
 * [media] has. Pulling down or Ctrl+R fetches it again. The button at the top shares the link when the device
 * [can][canShare], and copies it otherwise.
 */
@Composable
internal fun CharacterScreen(
    media: LazyPagingItems<CharacterMedia>,
    state: CharacterState,
    onEvent: (CharacterEvent) -> Unit,
    modifier: Modifier = Modifier,
    canShare: Boolean = true,
) {
    KeyboardShortcutAction(AppShortcuts.Refresh) { onEvent(CharacterEvent.Refresh) }
    if (!state.isRead) {
        Box(modifier.fillMaxSize())
        return
    }
    OpenedPortrait(state, onClose = { onEvent(CharacterEvent.PortraitClosed) })
    val grid = rememberLazyGridState()
    val scroll = rememberSaveable(saver = PageScroll.saver(grid)) { PageScroll(grid) }
    ScreenScaffold(
        modifier = modifier.testTag(TestTags.CHARACTER_SCREEN),
        topBar = { CharacterBar(state, scroll, onEvent, canShare) },
    ) { contentPadding ->
        Swapping(
            state = state,
            modifier = Modifier.fillMaxSize(),
            contentKey = { if (it.missingWhole == null) "page" else "missing" },
        ) { shown ->
            val reason = shown.missingWhole
            if (reason == null) {
                RefreshBox(shown.refreshing, { onEvent(CharacterEvent.Refresh) }, Modifier.fillMaxSize()) {
                    PageGrid(media, shown, scroll, onEvent, contentPadding)
                }
            } else {
                MissingMessage(reason, onEvent, Modifier.fillMaxSize().padding(contentPadding))
            }
        }
    }
}

/** Why there is not even a name to show. */
private val CharacterState.missingWhole: Missing? get() = missing.takeIf { character == null }

/** A tap on the bar goes back to the top. */
// `TopAppBar` is experimental in Material 3. Every opt-in is allowed where an API needs it (ADR-0014).
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CharacterBar(
    state: CharacterState,
    scroll: PageScroll,
    onEvent: (CharacterEvent) -> Unit,
    canShare: Boolean,
) {
    val scope = rememberCoroutineScope()
    TopAppBar(
        title = { BarTitle(state.character?.nameIn(state.nameLanguage).orEmpty(), isVisible = scroll.showsTitle) },
        modifier = Modifier
            .onBottom { scroll.barBottom = it }
            .pointerInput(scroll) { detectTapGestures { scope.launch { scroll.grid.animateScrollToItem(0) } } },
        navigationIcon = { BackButton(onClick = { onEvent(CharacterEvent.BackClicked) }) },
        actions = { ShareButton(onClick = { onEvent(CharacterEvent.ShareClicked) }, canShare) },
    )
}

/**
 * All of the page is one grid, so that the wheel scrolls it from beside it too, and only the posters on screen are
 * drawn. Everything but a poster takes the whole width.
 */
@Composable
private fun PageGrid(
    media: LazyPagingItems<CharacterMedia>,
    state: CharacterState,
    scroll: PageScroll,
    onEvent: (CharacterEvent) -> Unit,
    contentPadding: PaddingValues,
) {
    val margin = AniKansoTheme.spacing.medium
    SideEffect { scroll.onComposed(state.tab) }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val beside = ((maxWidth - AniKansoTheme.sizes.maxContentWidth) / 2).coerceAtLeast(0.dp) + margin
        val wait by LocalAniListCountdown.current.collectAsState(initial = null)
        AdaptiveGrid(
            modifier = Modifier.fillMaxSize(),
            minColumnWidth = posterColumnWidth,
            state = scroll.grid,
            contentPadding = contentPadding + PaddingValues(start = beside, end = beside, bottom = margin),
        ) {
            item(key = "header", span = { GridItemSpan(maxLineSpan) }) {
                CharacterHeader(state, onEvent, Modifier, onNameBottom = { bottom -> scroll.nameBottom = bottom })
            }
            stickyHeader(key = "tabs") {
                Tabs(
                    selected = state.tab,
                    onPick = { tab -> onEvent(CharacterEvent.TabPicked(tab)) },
                    modifier = Modifier.withoutMargins(margin).inViewWhilePinned { scroll.headerIsGone },
                )
            }
            when (state.tab) {
                CharacterTab.Info -> infoTab(state, isWaiting = wait != null, onEvent)
                CharacterTab.Media -> mediaTab(media, state, isWaiting = wait != null, onEvent)
            }
        }
    }
}

// `PrimaryTabRow` is experimental in Material 3. Every opt-in is allowed where an API needs it (ADR-0014).
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Tabs(selected: CharacterTab, onPick: (CharacterTab) -> Unit, modifier: Modifier = Modifier) {
    // What scrolls under the tabs mustn't show through.
    val color = MaterialTheme.colorScheme.background
    PrimaryTabRow(selected.ordinal, modifier.background(color), containerColor = color) {
        CharacterTab.entries.forEach { tab ->
            val (label, tag) = when (tab) {
                CharacterTab.Info -> Res.string.tab_info to TestTags.INFO_TAB
                CharacterTab.Media -> Res.string.tab_media to TestTags.MEDIA_TAB
            }
            Tab(
                selected = tab == selected,
                onClick = { onPick(tab) },
                modifier = Modifier.testTag(tag).pointerHoverIcon(PointerIcon.Hand),
                text = { Text(stringResource(label)) },
                unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

private fun LazyGridScope.infoTab(state: CharacterState, isWaiting: Boolean, onEvent: (CharacterEvent) -> Unit) {
    val info = state.info
    when {
        info != null -> wide("info") { InfoCard(info, state.unfolded, onEvent, Modifier.testTag(TestTags.INFO)) }
        state.missing != null -> wide("missing") { MissingMessage(state.missing, onEvent) }
        isWaiting -> wide("waiting") { LoadingMessage() }
        else -> wide("info-placeholder") { InfoCardPlaceholder() }
    }
}

private fun LazyGridScope.mediaTab(
    media: LazyPagingItems<CharacterMedia>,
    state: CharacterState,
    isWaiting: Boolean,
    onEvent: (CharacterEvent) -> Unit,
) {
    val content = media.loadState.toContent(media.itemCount)
    when {
        content is PagedContent.Items -> {
            items(media.itemCount, key = media.itemKey { it.position }) { index ->
                media[index]?.let { TitlePoster(it, state, onEvent, movingItem(MaterialTheme.motionScheme)) }
            }
            listEnd(content.end, onRetry = media::retry)
        }

        // The first titles come with the Info, so the list itself doesn't know why there are none.
        state.missing != null -> wide("missing") { MissingMessage(state.missing, onEvent) }

        content is PagedContent.Failed ->
            wide("media-failed") { LoadFailureMessage(content.failure, onRetry = media::retry) }

        content is PagedContent.Empty -> wide("media-empty") {
            StateMessage(icon = null, stringResource(Res.string.media_empty))
        }

        isWaiting -> wide("waiting") { LoadingMessage() }

        else -> items(PLACEHOLDERS, key = { "media-placeholder-$it" }) {
            MediaPosterPlaceholder(
                movingItem(MaterialTheme.motionScheme).loading(isSpoken = it == 0),
                hasLabel = true,
                hasVoiceActor = true,
                fillsWidth = true,
            )
        }
    }
}

/** An item as wide as the page. It fades in and out as the tabs change. */
private fun LazyGridScope.wide(key: String, content: @Composable () -> Unit) =
    item(key = key, span = { GridItemSpan(maxLineSpan) }) {
        Box(movingItem(MaterialTheme.motionScheme)) { content() }
    }

@Composable
private fun TitlePoster(
    item: CharacterMedia,
    state: CharacterState,
    onEvent: (CharacterEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val edit = editEntry(state.canEdit) { onEvent(CharacterEvent.EditEntryClicked(item.media.id)) }
    MediaPoster(
        media = item.media,
        titleLanguage = state.titleLanguage,
        modifier = modifier.testTag(TestTags.MEDIA_ITEM),
        label = item.role?.let { stringResource(it.label) },
        voiceActor = item.voiceActor,
        nameLanguage = state.nameLanguage,
        contextMenu = listOfNotNull(edit).toImmutableList(),
        longPress = edit,
        fillsWidth = true,
        onClick = { onEvent(CharacterEvent.TitleClicked(item.media.id)) },
    )
}

/** A character that AniList doesn't have comes with no "Retry": it would say the same again. */
@Composable
private fun MissingMessage(missing: Missing, onEvent: (CharacterEvent) -> Unit, modifier: Modifier = Modifier) {
    when (missing) {
        Missing.NotFound ->
            StateMessage(AppIcons.Error, stringResource(SharedRes.string.not_on_anilist), modifier)

        is Missing.Failed ->
            LoadFailureMessage(missing.failure, onRetry = { onEvent(CharacterEvent.Retry) }, modifier)
    }
}

/** The portrait over the page, while it is open. */
@Composable
private fun OpenedPortrait(state: CharacterState, onClose: () -> Unit) {
    val character = state.character ?: return
    if (!state.unfolded.portrait) return
    val name = stringResource(Res.string.portrait_of, character.nameIn(state.nameLanguage))
    PictureViewer(character.portrait(), name, onClose)
}

/** A few lines of them in most windows. */
private const val PLACEHOLDERS = 12
