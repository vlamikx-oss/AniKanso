// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.designsystem.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.stopScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.vlamikx.anikanso.core.designsystem.generated.resources.Res
import dev.vlamikx.anikanso.core.designsystem.generated.resources.drag_to_reorder
import dev.vlamikx.anikanso.core.designsystem.generated.resources.move_earlier
import dev.vlamikx.anikanso.core.designsystem.generated.resources.move_later
import dev.vlamikx.anikanso.core.designsystem.icon.AppIcons
import dev.vlamikx.anikanso.core.designsystem.preview.AniKansoPreview
import dev.vlamikx.anikanso.core.designsystem.preview.FormFactorPreviews
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyGridState

/**
 * An [AdaptiveGrid] of [items] that the user puts in order. A finger or a mouse drags a tile by the handle in its top
 * end corner. "Move earlier" and "Move later" move it one place: they are in the tile's context menu, which a click
 * opens too, and a screen reader offers them as actions.
 *
 * The grid shows a move at once and gives [onReorder] the whole new order, once per move and only when a dragged tile
 * is dropped. Pass that order back as [items]; other [items] replace what the grid shows.
 *
 * [key] tells the items apart. On Android it has to fit in a `Bundle`, such as a number or a string. [tile] draws an
 * item, with room for the handle of [ReorderHandleSize] over its top end corner, and nothing in it is clickable.
 */
@Composable
fun <T> ReorderableAdaptiveGrid(
    items: ImmutableList<T>,
    key: (T) -> Any,
    onReorder: (ImmutableList<T>) -> Unit,
    modifier: Modifier = Modifier,
    minColumnWidth: Dp = AniKansoTheme.sizes.minColumnWidth,
    state: LazyGridState = rememberLazyGridState(),
    contentPadding: PaddingValues = PaddingValues(AniKansoTheme.spacing.medium),
    lineGap: Dp = AniKansoTheme.spacing.medium,
    tile: @Composable (T) -> Unit,
) {
    val report by rememberUpdatedState(onReorder)
    val order = remember { TileOrder(items) }
    SideEffect(items) { order.replace(items) }
    val scope = rememberCoroutineScope()
    val dragState = rememberReorderableLazyGridState(
        lazyGridState = state,
        // Scrolls while a tile is held near the visible edge, not under a bar the padding makes room for.
        scrollThresholdPadding = PaddingValues(
            top = contentPadding.calculateTopPadding(),
            bottom = contentPadding.calculateBottomPadding(),
        ),
    ) { from, to ->
        order.move(from = order.tiles.indexOfFirst { key(it) == from.key }, to = to.index)
    }

    fun moveByOne(from: Int, step: Int) {
        val to = from + step
        val scroll = state.scrollToShowMove(from, to)
        // Otherwise the grid scrolls along with its first visible tile when that one moves.
        state.requestScrollToItem(state.firstVisibleItemIndex, state.firstVisibleItemScrollOffset)
        order.move(from, to)
        report(order.tiles)
        if (scroll != 0f) scope.launch { state.animateScrollBy(scroll) }
    }

    fun drop() {
        val changed = order.endDrag()
        // Launched, so that a grid which goes away while a tile is held reports nothing.
        scope.launch {
            if (changed) report(order.tiles)
            // The library first scrolls a tile that is partly out of view, and lifts it after that. A drop that comes
            // sooner has to end the scroll, or the tile would be lifted with nothing holding it.
            state.stopScroll()
        }
    }

    AdaptiveGrid(modifier, minColumnWidth, state, contentPadding, lineGap) {
        itemsIndexed(order.tiles, key = { _, item -> key(item) }) { index, item ->
            ReorderableItem(dragState, key(item)) { dragging ->
                ReorderableTile(
                    lifted = dragging,
                    onMoveEarlier = if (index > 0) ({ moveByOne(index, step = -1) }) else null,
                    onMoveLater = if (index < order.tiles.lastIndex) ({ moveByOne(index, step = 1) }) else null,
                    handle = {
                        DragHandle(
                            Modifier.draggableHandle(
                                onDragStarted = { order.startDrag() },
                                onDragStopped = ::drop,
                            ),
                        )
                    },
                ) {
                    tile(item)
                }
            }
        }
    }
}

/** The order a [ReorderableAdaptiveGrid] shows, which runs ahead of its caller's while a tile is dragged. */
@Stable
private class TileOrder<T>(initial: ImmutableList<T>) {
    var tiles: ImmutableList<T> by mutableStateOf(initial)
        private set
    private var beforeDrag: ImmutableList<T>? = null

    fun move(from: Int, to: Int) {
        if (from !in tiles.indices || to !in tiles.indices) return
        tiles = tiles.toMutableList().apply { add(to, removeAt(from)) }.toImmutableList()
    }

    /** Shows the caller's [items], from which a drag that goes on counts its change. */
    fun replace(items: ImmutableList<T>) {
        tiles = items
        if (beforeDrag != null) beforeDrag = items
    }

    fun startDrag() {
        beforeDrag = tiles
    }

    /** Whether the drag that ends changed the order. */
    fun endDrag(): Boolean = (beforeDrag != null && beforeDrag != tiles).also { beforeDrag = null }
}

/** How far to scroll so that the tile at [from] is wholly in view once it is at [to], the place before or after it. */
private fun LazyGridState.scrollToShowMove(from: Int, to: Int): Float {
    val info = layoutInfo
    val current = info.visibleItemsInfo.find { it.index == from } ?: return 0f
    // A place that isn't laid out is in the row above or below.
    val rowHeight = current.size.height + info.mainAxisItemSpacing
    val top = info.visibleItemsInfo.find { it.index == to }?.offset?.y
        ?: (current.offset.y + if (to > from) rowHeight else -rowHeight)
    val overflow = top + current.size.height - (info.viewportEndOffset - info.afterContentPadding)
    return when {
        top < 0 -> top.toFloat()
        overflow > 0 -> overflow.toFloat()
        else -> 0f
    }
}

/** A tile with its menu and its [handle], raised above the others while it is [lifted]. */
@Composable
private fun ReorderableTile(
    lifted: Boolean,
    onMoveEarlier: (() -> Unit)?,
    onMoveLater: (() -> Unit)?,
    handle: @Composable () -> Unit,
    content: @Composable () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val motion = MaterialTheme.motionScheme
    val elevation by animateDpAsState(if (lifted) LiftedElevation else 0.dp, motion.fastSpatialSpec())
    val scale by animateFloatAsState(if (lifted) LIFTED_SCALE else 1f, motion.fastSpatialSpec())
    // Keeps the tile's text readable over the tiles it passes.
    val container by animateColorAsState(
        if (lifted) colors.surfaceContainerHighest else colors.surfaceContainerHighest.copy(alpha = 0f),
        motion.fastEffectsSpec(),
    )
    val earlier = stringResource(Res.string.move_earlier)
    val later = stringResource(Res.string.move_later)
    Surface(
        modifier = Modifier.graphicsLayer {
            scaleX = scale
            scaleY = scale
        },
        shape = RoundedCornerShape(AniKansoTheme.sizes.coverCorner),
        color = container,
        contentColor = colors.onSurface,
        shadowElevation = elevation,
    ) {
        ClickableSurface(
            onClick = null,
            contextMenu = listOfNotNull(
                onMoveEarlier?.let { ContextMenuItem(earlier, it) },
                onMoveLater?.let { ContextMenuItem(later, it) },
            ).toPersistentList(),
        ) {
            Box {
                content()
                Box(Modifier.align(Alignment.TopEnd)) { handle() }
            }
        }
    }
}

/** Named by a tooltip, but silent for a screen reader, which moves the tile by its actions. */
@Composable
private fun DragHandle(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.keepPressFromTile().pointerHoverIcon(PointerIcon.Hand).size(ReorderHandleSize),
        contentAlignment = Alignment.Center,
    ) {
        Tooltip(stringResource(Res.string.drag_to_reorder), Modifier.clearAndSetSemantics {}) {
            Surface(
                modifier = Modifier.size(HandleSize),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.secondaryContainer,
            ) {
                Icon(
                    AppIcons.DragHandle.painter(),
                    contentDescription = null,
                    modifier = Modifier.padding(AniKansoTheme.spacing.extraSmall),
                )
            }
        }
    }
}

/**
 * Takes each press before the tile sees it. Otherwise a press that rests on the handle before it drags would be the
 * tile's long press, which opens the menu and ends the drag.
 */
private fun Modifier.keepPressFromTile(): Modifier = pointerInput(Unit) {
    awaitEachGesture { awaitFirstDown(requireUnconsumed = false).consume() }
}

/** What the handle takes of the top end corner of a tile. */
val ReorderHandleSize = 48.dp

private val LiftedElevation = 8.dp
private const val LIFTED_SCALE = 1.05f
private val HandleSize = 32.dp

@FormFactorPreviews
@Composable
internal fun ReorderableAdaptiveGridPreview() {
    AniKansoPreview {
        Surface(Modifier.fillMaxSize()) {
            ReorderableAdaptiveGrid(
                items = PreviewTiles,
                key = { it },
                onReorder = {},
                minColumnWidth = AniKansoTheme.sizes.posterWidth,
            ) { title ->
                PreviewTile(title)
            }
        }
    }
}

/** The second tile as it looks while it is dragged. */
@FormFactorPreviews
@Composable
internal fun ReorderableTileLiftedPreview() {
    AniKansoPreview {
        Surface(Modifier.fillMaxSize()) {
            AdaptiveGrid(minColumnWidth = AniKansoTheme.sizes.posterWidth) {
                itemsIndexed(PreviewTiles) { index, title ->
                    ReorderableTile(
                        lifted = index == 1,
                        onMoveEarlier = {},
                        onMoveLater = {},
                        handle = { DragHandle() },
                    ) {
                        PreviewTile(title)
                    }
                }
            }
        }
    }
}

@Composable
private fun PreviewTile(title: String) {
    Column(verticalArrangement = Arrangement.spacedBy(AniKansoTheme.spacing.extraSmall)) {
        Surface(
            modifier = Modifier.fillMaxWidth().aspectRatio(PREVIEW_COVER_RATIO),
            shape = RoundedCornerShape(AniKansoTheme.sizes.coverCorner),
            color = MaterialTheme.colorScheme.tertiaryContainer,
            content = {},
        )
        Text(title, Modifier.padding(AniKansoTheme.spacing.extraSmall), style = MaterialTheme.typography.titleSmall)
    }
}

private val PreviewTiles = List(PREVIEW_TILE_COUNT) { "Title ${it + 1}" }.toPersistentList()
private const val PREVIEW_TILE_COUNT = 7
private const val PREVIEW_COVER_RATIO = 2f / 3f
