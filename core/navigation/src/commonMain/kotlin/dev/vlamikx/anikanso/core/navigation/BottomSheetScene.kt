// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.navigation

import androidx.compose.runtime.Composable
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavMetadataKey
import androidx.navigation3.runtime.contains
import androidx.navigation3.runtime.metadata
import androidx.navigation3.scene.OverlayScene
import androidx.navigation3.scene.Scene
import androidx.navigation3.scene.SceneStrategy
import androidx.navigation3.scene.SceneStrategyScope

/** The metadata that makes an entry a sheet: `entry<EditEntryKey>(metadata = BottomSheet.metadata()) { key -> … }`. */
object BottomSheet {
    fun metadata(): Map<String, Any> = metadata { put(BottomSheetKey, BottomSheet) }
}

/** What draws a sheet around its content, in a window of its own. The Composition root gives the app's. */
fun interface SheetFrame {

    /**
     * Draws [content] in a sheet. It calls [onDismiss] once the user has closed it, and tells [closing] how the sheet goes
     * away when the app closes it.
     */
    @Composable
    fun Sheet(closing: SheetClosing, onDismiss: () -> Unit, content: @Composable () -> Unit)
}

/** How a sheet goes away. Its entry stays drawn until that is done. */
class SheetClosing internal constructor() {
    internal var hide: suspend () -> Unit = {}
        private set

    fun with(hide: suspend () -> Unit) {
        this.hide = hide
    }
}

/**
 * Shows an entry that has [BottomSheet.metadata] in a sheet from [frame], over the screens below it on the back stack,
 * which the other strategies draw. Put it before those.
 */
class BottomSheetSceneStrategy<T : Any>(private val frame: SheetFrame) : SceneStrategy<T> {

    override fun SceneStrategyScope<T>.calculateScene(entries: List<NavEntry<T>>): Scene<T>? {
        val sheet = entries.lastOrNull()?.takeIf { BottomSheetKey in it.metadata } ?: return null
        val below = entries.dropLast(1)
        // Nothing is under a sheet that is alone, so it is a screen then.
        return if (below.isEmpty()) null else BottomSheetScene(sheet, below, frame, onBack)
    }
}

/**
 * The [sheet] over the scene of the entries [below].
 *
 * `NavDisplay` keeps the first scene with a [key] for as long as the sheet is open, also after a resize has changed the
 * scenes below. So the same one that drew the sheet closes it.
 */
private class BottomSheetScene<T : Any>(
    private val sheet: NavEntry<T>,
    private val below: List<NavEntry<T>>,
    private val frame: SheetFrame,
    private val onBack: () -> Unit,
) : OverlayScene<T> {

    override val key: Any = sheet.contentKey
    override val entries: List<NavEntry<T>> = listOf(sheet)
    override val previousEntries: List<NavEntry<T>> = below
    override val overlaidEntries: List<NavEntry<T>> = below

    private val closing = SheetClosing()

    /** A second Escape while the sheet slides away must not close the screen below it too. */
    private var isClosed = false

    override val content: @Composable () -> Unit = {
        frame.Sheet(closing, onDismiss = ::dismiss) { sheet.Content() }
    }

    private fun dismiss() {
        if (isClosed) return
        isClosed = true
        onBack()
    }

    override suspend fun onRemove() {
        isClosed = true
        closing.hide()
    }

    override fun equals(other: Any?): Boolean =
        this === other || (other is BottomSheetScene<*> && sheet == other.sheet && below == other.below)

    override fun hashCode(): Int = 31 * sheet.hashCode() + below.hashCode()
}

// The metadata map is keyed by `toString()`, so the key names itself in full.
private data object BottomSheetKey : NavMetadataKey<BottomSheet> {
    override fun toString() = "dev.vlamikx.anikanso.core.navigation.BottomSheetKey"
}
