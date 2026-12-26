// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.home.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.vlamikx.anikanso.core.designsystem.component.CenteredPane
import dev.vlamikx.anikanso.core.designsystem.component.ContextMenuItem
import dev.vlamikx.anikanso.core.designsystem.component.ExpandButton
import dev.vlamikx.anikanso.core.designsystem.icon.AppIcons
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.designsystem.theme.BlockColor
import dev.vlamikx.anikanso.core.designsystem.theme.BlockTheme
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.resources.generated.resources.edit_entry
import dev.vlamikx.anikanso.core.resources.generated.resources.type_anime
import dev.vlamikx.anikanso.core.resources.generated.resources.type_manga
import dev.vlamikx.anikanso.core.ui.media.BlockItem
import dev.vlamikx.anikanso.core.ui.media.LibraryItem
import dev.vlamikx.anikanso.feature.home.domain.HomeSection
import dev.vlamikx.anikanso.feature.home.presentation.generated.resources.Res
import dev.vlamikx.anikanso.feature.home.presentation.generated.resources.section_airing
import dev.vlamikx.anikanso.feature.home.presentation.generated.resources.section_continue_reading
import dev.vlamikx.anikanso.feature.home.presentation.generated.resources.section_continue_watching
import dev.vlamikx.anikanso.feature.home.presentation.generated.resources.section_new_episodes
import dev.vlamikx.anikanso.feature.home.presentation.generated.resources.show_all
import dev.vlamikx.anikanso.feature.home.presentation.generated.resources.show_fewer
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import dev.vlamikx.anikanso.core.resources.generated.resources.Res as SharedRes

/**
 * A block for the anime and one for the manga, each with its sections: side by side where both have room, and one below
 * the other elsewhere. A type without any section has no block.
 */
@Composable
internal fun HomeBlocks(
    state: HomeState.Viewer,
    content: HomeContent.Loaded,
    onEvent: (HomeEvent) -> Unit,
    contentPadding: PaddingValues,
) {
    val blocks = MediaType.entries.map { type -> type to content.sections.filter { it.section.type == type } }
        .filter { (_, sections) -> sections.isNotEmpty() }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val gap = AniKansoTheme.spacing.medium
        val sideBySide = blocks.size > 1 && maxWidth >= AniKansoTheme.sizes.minColumnWidth * 2 + gap * 3
        if (sideBySide) {
            Row(Modifier.padding(horizontal = gap), horizontalArrangement = Arrangement.spacedBy(gap)) {
                blocks.forEach { block ->
                    BlockColumn(listOf(block), state, onEvent, contentPadding, Modifier.weight(1f))
                }
            }
        } else {
            BlockColumn(
                blocks,
                state,
                onEvent,
                contentPadding,
                Modifier.padding(horizontal = AniKansoTheme.spacing.small),
            )
        }
    }
}

/** The [blocks] in a column that scrolls. Its rows are items of the list themselves: an unfolded section can be long. */
@Composable
private fun BlockColumn(
    blocks: List<Pair<MediaType, List<ShownSection>>>,
    state: HomeState.Viewer,
    onEvent: (HomeEvent) -> Unit,
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
) {
    val rows = remember(blocks, state.unfolded) {
        blocks.flatMap { (type, sections) -> blockRows(type, sections, state.unfolded) }
    }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val onToggle = { row: BlockRow.Toggle ->
        val title = rows.indexOfFirst { it is BlockRow.Title && it.section == row.section }
        onEvent(HomeEvent.SectionToggled(row.section))
        // Folding a long section takes away what is on screen, so go back to where it starts.
        if (row.isUnfolded && listState.firstVisibleItemIndex > title) {
            scope.launch { listState.scrollToItem(title) }
        }
    }
    LazyColumn(modifier.fillMaxSize(), listState, contentPadding) {
        items(rows, key = { it.key }, contentType = { it::class }) { row ->
            CenteredPane {
                BlockTheme(if (row.type == MediaType.MANGA) BlockColor.Tertiary else BlockColor.Primary) {
                    when (row) {
                        is BlockRow.Heading -> Heading(row)
                        is BlockRow.Title -> SectionTitle(row.section)
                        is BlockRow.Entry -> Entry(row.item, state, onEvent)
                        is BlockRow.Toggle -> Toggle(row, onToggle = { onToggle(row) })
                        is BlockRow.End -> End()
                    }
                }
            }
        }
    }
}

/** One item of a [BlockColumn], in the block of its [type]. */
private sealed interface BlockRow {
    val type: MediaType
    val key: Any

    data class Heading(override val type: MediaType, val count: Int) : BlockRow {
        override val key get() = "heading $type"
    }

    data class Title(val section: HomeSection) : BlockRow {
        override val type get() = section.type
        override val key get() = "title $section"
    }

    data class Entry(val item: LibraryItem, override val type: MediaType) : BlockRow {
        override val key get() = item.media.id
    }

    data class Toggle(val section: HomeSection, val count: Int, val isUnfolded: Boolean) : BlockRow {
        override val type get() = section.type
        override val key get() = "toggle $section"
    }

    data class End(override val type: MediaType) : BlockRow {
        override val key get() = "end $type"
    }
}

private fun blockRows(type: MediaType, sections: List<ShownSection>, unfolded: Set<HomeSection>): List<BlockRow> =
    buildList {
        add(BlockRow.Heading(type, sections.sumOf { it.items.size }))
        sections.forEach { (section, items) ->
            val isUnfolded = section in unfolded
            add(BlockRow.Title(section))
            (if (isUnfolded) items else items.take(section.rowsAtFirst)).forEach { add(BlockRow.Entry(it, type)) }
            if (items.size > section.rowsAtFirst) add(BlockRow.Toggle(section, items.size, isUnfolded))
        }
        add(BlockRow.End(type))
    }

/** The manga have one section, so it has room for more. */
private val HomeSection.rowsAtFirst: Int
    get() = if (this == HomeSection.ContinueReading) READING_AT_FIRST else WATCHING_AT_FIRST

@Composable
private fun Heading(row: BlockRow.Heading) {
    val isManga = row.type == MediaType.MANGA
    val colors = MaterialTheme.colorScheme
    val style = MaterialTheme.typography.titleLarge
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.extraLarge.copy(bottomStart = CornerSize(0.dp), bottomEnd = CornerSize(0.dp)))
            .background(colors.primaryContainer)
            .padding(horizontal = AniKansoTheme.spacing.medium, vertical = AniKansoTheme.spacing.small)
            .semantics(mergeDescendants = true) { heading() },
        horizontalArrangement = Arrangement.spacedBy(AniKansoTheme.spacing.small),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = (if (isManga) AppIcons.Chapters else AppIcons.Episodes).painter(filled = true),
            contentDescription = null,
            modifier = Modifier.size(with(LocalDensity.current) { style.lineHeight.toDp() }),
            tint = colors.onPrimaryContainer,
        )
        Text(
            text = stringResource(if (isManga) SharedRes.string.type_manga else SharedRes.string.type_anime),
            modifier = Modifier.weight(1f),
            color = colors.onPrimaryContainer,
            style = style,
        )
        Text("${row.count}", color = colors.onPrimaryContainer, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
private fun SectionTitle(section: HomeSection) {
    Text(
        text = stringResource(section.title),
        modifier = Modifier
            .onBlock()
            .padding(horizontal = AniKansoTheme.spacing.medium)
            .padding(top = AniKansoTheme.spacing.medium, bottom = AniKansoTheme.spacing.extraSmall)
            .semantics { heading() },
        color = MaterialTheme.colorScheme.primary,
        style = MaterialTheme.typography.titleSmall,
    )
}

@Composable
private fun Entry(item: LibraryItem, state: HomeState.Viewer, onEvent: (HomeEvent) -> Unit) {
    val haptics = LocalHapticFeedback.current
    val edit = ContextMenuItem(stringResource(SharedRes.string.edit_entry)) {
        onEvent(HomeEvent.EditClicked(item.media.id))
    }
    BlockItem(
        item = item,
        now = state.now,
        layout = state.layout,
        onClick = { onEvent(HomeEvent.TitleClicked(item.media.id)) },
        onPlusOne = {
            // A light tick, on every version of Android that the app runs on.
            haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
            onEvent(HomeEvent.PlusOneClicked(item.media.id))
        },
        modifier = Modifier.onBlock(),
        contextMenu = persistentListOf(edit),
        longPress = edit,
    )
}

@Composable
private fun Toggle(row: BlockRow.Toggle, onToggle: () -> Unit) {
    ExpandButton(
        label = if (row.isUnfolded) {
            stringResource(
                Res.string.show_fewer,
            )
        } else {
            stringResource(Res.string.show_all, row.count)
        },
        isExpanded = row.isUnfolded,
        onToggle = onToggle,
        modifier = Modifier.onBlock().padding(horizontal = AniKansoTheme.spacing.small),
    )
}

/** The round end of a block, and the gap below it. */
@Composable
private fun End() {
    val shape = MaterialTheme.shapes.extraLarge.copy(topStart = CornerSize(0.dp), topEnd = CornerSize(0.dp))
    Spacer(
        Modifier
            .padding(bottom = AniKansoTheme.spacing.medium)
            .clip(shape)
            .onBlock()
            .height(AniKansoTheme.spacing.large),
    )
}

/** The ground of a block, which goes on from row to row. */
@Composable
@ReadOnlyComposable
private fun Modifier.onBlock(): Modifier = fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainerLow)

private val HomeSection.title: StringResource
    get() = when (this) {
        HomeSection.ContinueWatching -> Res.string.section_continue_watching
        HomeSection.NewEpisodes -> Res.string.section_new_episodes
        HomeSection.Airing -> Res.string.section_airing
        HomeSection.ContinueReading -> Res.string.section_continue_reading
    }

/** The rows of a section that show until it is unfolded. */
private const val WATCHING_AT_FIRST = 3
private const val READING_AT_FIRST = 5
