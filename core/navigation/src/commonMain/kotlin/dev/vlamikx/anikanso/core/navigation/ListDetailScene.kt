// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.navigation

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavMetadataKey
import androidx.navigation3.runtime.contains
import androidx.navigation3.runtime.get
import androidx.navigation3.runtime.metadata
import androidx.navigation3.scene.Scene
import androidx.navigation3.scene.SceneStrategy
import androidx.navigation3.scene.SceneStrategyScope

/**
 * The metadata that makes entries the list and the detail of the [ListDetailSceneStrategy]:
 *
 * ```
 * entry<CharactersKey>(metadata = ListDetailPanes.list(detailPlaceholder = { … })) { … }
 * entry<CharacterDetailKey>(metadata = ListDetailPanes.detail()) { key -> … }
 * ```
 */
object ListDetailPanes {

    /** A list entry. On a wide window, [detailPlaceholder] fills the detail pane until a detail is open. */
    fun list(detailPlaceholder: @Composable () -> Unit = {}): Map<String, Any> =
        metadata { put(ListPaneKey, ListPane(detailPlaceholder)) }

    /** A detail entry. On a wide window it shows beside the list entry right below it on the back stack. */
    fun detail(): Map<String, Any> = metadata { put(DetailPaneKey, DetailPane) }
}

/**
 * Shows a list entry and the detail entry on top of it side by side when the window is at least [MinTwoPaneWidth]
 * wide, and one of them at a time when it isn't. Every other entry is left to the next strategy.
 *
 * It replaces Material 3 Adaptive's `ListDetailSceneStrategy` (spike S4, BLUEPRINT §14). On desktop, after the window
 * was resized between one and two panes and the user went back, its panes went blank and stayed blank. Navigation 3's
 * own single-pane scene went blank the same way, so this strategy shows the single pane of a list-detail flow too:
 * see [ListDetailScene].
 *
 * [twoPanes] says whether the window is wide enough; use [rememberListDetailSceneStrategy], which works it out.
 * [paneSeparator] is drawn between the two panes.
 */
class ListDetailSceneStrategy<T : Any>(
    private val twoPanes: Boolean,
    private val paneSeparator: @Composable () -> Unit = {},
) : SceneStrategy<T> {

    override fun SceneStrategyScope<T>.calculateScene(entries: List<NavEntry<T>>): Scene<T>? {
        val top = entries.lastOrNull() ?: return null
        val detail = top.takeIf { DetailPaneKey in it.metadata }
        val list = (if (detail == null) top else entries.getOrNull(entries.lastIndex - 1))
            ?.takeIf { ListPaneKey in it.metadata }
            ?: return null
        return ListDetailScene(
            key = list.contentKey,
            previousEntries = entries.dropLast(1),
            list = list,
            detail = detail,
            twoPanes = twoPanes,
            paneSeparator = paneSeparator,
        )
    }
}

/**
 * The [ListDetailSceneStrategy] for the current window: two panes once the scenes have at least [MinTwoPaneWidth]. It
 * changes as the window is resized, folded or unfolded.
 *
 * [availableWidth] is the width the scenes are drawn in. It is the window's by default; pass less when app chrome,
 * such as a navigation rail, takes part of the window.
 */
@Composable
fun <T : Any> rememberListDetailSceneStrategy(
    paneSeparator: @Composable () -> Unit = {},
    availableWidth: Dp = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.width.toDp() },
): ListDetailSceneStrategy<T> {
    val twoPanes = availableWidth >= MinTwoPaneWidth
    return remember(twoPanes, paneSeparator) { ListDetailSceneStrategy(twoPanes, paneSeparator) }
}

/**
 * The narrowest window that shows two panes: Material's medium width, which an unfolded foldable and a tablet have, and
 * a phone in portrait doesn't.
 */
val MinTwoPaneWidth: Dp = 600.dp

/** The widest the list pane gets. It takes up to 40% of the width below that. */
private val MaxListPaneWidth = 360.dp

/**
 * The list with its detail or placeholder in two panes, or the top one of them alone.
 *
 * Its [key] is the list's, in every state: one pane or two, with a detail or without. So Navigation 3 sees one scene
 * for the whole flow, and never has to share the list and the detail between two scenes. That sharing is what went
 * wrong (spike S4): after a resize between one and two panes, an entry stayed assigned to a scene that was gone, and
 * nothing drew it.
 *
 * The scene animates between the list and the detail itself, in one pane. The cost is that predictive back doesn't
 * preview the list behind the detail; the back gesture still works.
 */
private data class ListDetailScene<T : Any>(
    override val key: Any,
    override val previousEntries: List<NavEntry<T>>,
    val list: NavEntry<T>,
    val detail: NavEntry<T>?,
    val twoPanes: Boolean,
    val paneSeparator: @Composable () -> Unit,
) : Scene<T> {

    override val entries: List<NavEntry<T>> = listOfNotNull(list, detail)

    override val content: @Composable () -> Unit = {
        if (twoPanes) TwoPanes() else OnePane()
    }

    /** The detail slides in over the list from the end, and out again towards it. */
    @Composable
    private fun OnePane() {
        AnimatedContent(
            targetState = detail ?: list,
            contentKey = { it.contentKey },
            transitionSpec = {
                if (targetState.contentKey != list.contentKey) {
                    slideInHorizontally { it } togetherWith slideOutHorizontally { -it / SLIDE_PARALLAX }
                } else {
                    slideInHorizontally { -it / SLIDE_PARALLAX } togetherWith slideOutHorizontally { it }
                }
            },
            label = "list-detail",
        ) { entry ->
            entry.Content()
        }
    }

    @Composable
    private fun TwoPanes() {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val listWidth = min(maxWidth * LIST_PANE_FRACTION, MaxListPaneWidth)
            Row(Modifier.fillMaxSize()) {
                Box(Modifier.width(listWidth).fillMaxHeight()) { list.Content() }
                paneSeparator()
                Box(Modifier.weight(1f).fillMaxHeight()) {
                    if (detail != null) detail.Content() else list.metadata[ListPaneKey]?.detailPlaceholder?.invoke()
                }
            }
        }
    }
}

private const val LIST_PANE_FRACTION = 0.4f

/** The screen underneath moves by this fraction of the width only, behind the one that slides over it. */
private const val SLIDE_PARALLAX = 4

private class ListPane(val detailPlaceholder: @Composable () -> Unit)

private data object DetailPane

// The metadata map is keyed by `toString()`, so each key names itself in full.
private data object ListPaneKey : NavMetadataKey<ListPane> {
    override fun toString() = "dev.vlamikx.anikanso.core.navigation.ListPaneKey"
}

private data object DetailPaneKey : NavMetadataKey<DetailPane> {
    override fun toString() = "dev.vlamikx.anikanso.core.navigation.DetailPaneKey"
}
