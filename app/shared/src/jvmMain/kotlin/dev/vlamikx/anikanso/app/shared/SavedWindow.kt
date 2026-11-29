// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.app.shared

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.isSpecified
import androidx.compose.ui.window.FrameWindowScope
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.WindowState
import dev.vlamikx.anikanso.core.datastore.Setting
import dev.vlamikx.anikanso.core.datastore.SettingsStore
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import java.awt.Rectangle
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.milliseconds

/** About the height of a title bar, in dp. The window's position is the top left corner of its title bar. */
private const val TITLE_BAR_HEIGHT = 32

/** How wide a part of the title bar has to be on a screen for the window to keep its position, in dp. */
private const val MIN_GRABBABLE_WIDTH = 64

/** How tall a part of the title bar has to be on a screen for the window to keep its position, in dp. */
private const val MIN_GRABBABLE_HEIGHT = 16

/** How long the window's bounds have to stay the same before they count as the floating window's. */
private val FLOATING_BOUNDS_SETTLED = 300.milliseconds

/** How the text of [SavedWindowSetting] names each placement. One table for both ways, so they can't disagree. */
private val StoredPlacementNames = mapOf(true to "maximized", false to "floating")

/** The fields of the text of [SavedWindowSetting]. */
private const val SAVED_WINDOW_FIELDS = 5

/** A window's position and size while it floats, which a maximized window no longer shows. */
@Immutable
internal data class FloatingBounds(val position: WindowPosition, val size: DpSize)

/**
 * The position and size the window in [state] had the last time it floated, for [saveWindowPlacement] to keep while
 * the window is maximized. Bounds count once they have stayed the same for a moment: the system resizes a window it
 * maximizes a little before it says the window is maximized.
 */
@OptIn(FlowPreview::class) // `debounce`, stable in use for years.
@Composable
internal fun rememberFloatingBounds(state: WindowState): State<FloatingBounds> {
    val floating = remember(state) { mutableStateOf(FloatingBounds(state.position, state.size)) }
    LaunchedEffect(state) {
        snapshotFlow { Triple(state.placement, state.position, state.size) }
            .debounce(FLOATING_BOUNDS_SETTLED)
            .filter { (placement) -> placement == WindowPlacement.Floating }
            .collect { (_, position, size) -> floating.value = FloatingBounds(position, size) }
    }
    return floating
}

/**
 * Keeps where the window in [state] is in the settings file, for [restoredWindowState] at the next launch: whether it
 * is maximized, and its position and size, or those of [lastFloating] while it is maximized. A window the system
 * hasn't given a position keeps only its size. The shell calls this once the window is closed, so a session that ends
 * without closing it, such as a crash, keeps the placement of the launch before.
 */
internal suspend fun SettingsStore.saveWindowPlacement(
    state: WindowState,
    lastFloating: FloatingBounds? = null,
): Result<Unit> = set(SavedWindowSetting, state.toSavedWindow(lastFloating))

/**
 * The window as the app last left it, on one of [screens], the screens' bounds in the same units as the window's
 * position. A window left where none of [screens] shows its title bar any more, such as on a screen that was unplugged,
 * opens where the system puts a new window instead, at the size it had if that fits on one of [screens] and at the
 * default size if not. The first launch opens a window of the default size there.
 */
internal suspend fun SettingsStore.restoredWindowState(screens: List<Rectangle>): WindowState {
    val saved = value(SavedWindowSetting).first() ?: return WindowState()
    val position = saved.positionOnAnyOf(screens)
    val size = DpSize(saved.width.dp, saved.height.dp)
    return WindowState(
        placement = if (saved.maximized) WindowPlacement.Maximized else WindowPlacement.Floating,
        position = position ?: WindowPosition.PlatformDefault,
        size = if (position != null || saved.fitsOnAnyOf(screens)) size else WindowState().size,
    )
}

/**
 * Gives the window the size it opened with in [state] once more, after its first frame as a floating window: right
 * away for a window that opens floating, and when the user first restores one that opens maximized. On Linux, Java
 * sizes a new window before the window manager has said how wide its frame is, from a guess, and keeps the content's
 * size when the real frame differs, so the window floats a few pixels off the size it was given. As the size is saved
 * again at every close, the window would shrink a little at every launch. By then the real frame is known.
 */
@Composable
internal fun FrameWindowScope.OpenAtTheRequestedSize(state: WindowState) {
    val requested = remember(state) { state.size }
    LaunchedEffect(state) {
        if (!requested.isSpecified) return@LaunchedEffect
        snapshotFlow { state.placement }.first { it == WindowPlacement.Floating }
        // The frame of the floating window is drawn after the first of these, and known by the second.
        withFrameNanos { }
        withFrameNanos { }
        window.setSize(requested.width.whole, requested.height.whole)
    }
}

/** Where the window was when the app closed: its position, if the system had given it one, and its size, in dp. */
private data class SavedWindow(val x: Int?, val y: Int?, val width: Int, val height: Int, val maximized: Boolean)

/** This window as it is kept, with the bounds of [lastFloating] while it is maximized. */
private fun WindowState.toSavedWindow(lastFloating: FloatingBounds?): SavedWindow {
    val maximized = placement == WindowPlacement.Maximized
    val bounds = lastFloating?.takeIf { maximized } ?: FloatingBounds(position, size)
    val position = bounds.position.takeIf { it.isSpecified }
    return SavedWindow(
        x = position?.x?.whole,
        y = position?.y?.whole,
        width = bounds.size.width.whole,
        height = bounds.size.height.whole,
        maximized = maximized,
    )
}

/**
 * The window's saved position, if enough of its title bar is there on one of [screens] for the user to grab it and
 * move the window.
 */
private fun SavedWindow.positionOnAnyOf(screens: List<Rectangle>): WindowPosition? {
    if (x == null || y == null) return null
    val titleBar = Rectangle(x, y, width, TITLE_BAR_HEIGHT)
    val grabbable = screens.any { screen ->
        val visible = titleBar.intersection(screen)
        visible.width >= MIN_GRABBABLE_WIDTH && visible.height >= MIN_GRABBABLE_HEIGHT
    }
    return if (grabbable) WindowPosition(x.dp, y.dp) else null
}

/** Whether the window's size fits on one of [screens]. */
private fun SavedWindow.fitsOnAnyOf(screens: List<Rectangle>): Boolean =
    screens.any { screen -> width <= screen.width && height <= screen.height }

/** The whole number of dp, as a window's bounds are kept and as Java takes them. */
private val Dp.whole: Int get() = value.roundToInt()

/**
 * The window, written as `x,y,width,height,maximized` or `…,floating`, with `x` and `y` empty when the window had no
 * position. Text in any other shape, such as a newer version could write, reads as no saved window.
 */
private val SavedWindowSetting = Setting<SavedWindow?>(
    name = "window_placement",
    default = null,
    encode = { saved ->
        saved?.run { "${x ?: ""},${y ?: ""},$width,$height,${StoredPlacementNames.getValue(maximized)}" }.orEmpty()
    },
    decode = ::decodeSavedWindow,
)

/** The window written in [stored], or null when the text has another shape. */
private fun decodeSavedWindow(stored: String): SavedWindow? {
    val fields = stored.split(",").takeIf { it.size == SAVED_WINDOW_FIELDS } ?: return null
    val x = fields[0].toIntOrNull()
    val y = fields[1].toIntOrNull()
    val width = fields[2].toIntOrNull()?.takeIf { it > 0 }
    val height = fields[3].toIntOrNull()?.takeIf { it > 0 }
    val maximized = StoredPlacementNames.entries.firstOrNull { it.value == fields[4] }?.key
    val complete = width != null && height != null && maximized != null
    return if (complete && (x == null) == (y == null)) SavedWindow(x, y, width, height, maximized) else null
}
