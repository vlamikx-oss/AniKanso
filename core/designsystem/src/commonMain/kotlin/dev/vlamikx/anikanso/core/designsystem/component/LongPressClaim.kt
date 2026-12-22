// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.designsystem.component

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.ViewConfiguration
import androidx.compose.ui.unit.DpSize

/**
 * Whether the finger that is down is on something with a [Tooltip], whose long press then isn't the one of the
 * [ClickableSurface] around it.
 *
 * Material's tooltip doesn't consume the press it waits on, so that a tap still reaches the control below it. The
 * surface would see the same long press, and open its menu over the tooltip.
 */
internal class LongPressClaim {
    /** Read when a long press fires, never while composing, so it isn't a Compose state. */
    var taken: Boolean = false
}

/** The claim of the nearest [ClickableSurface] with a context menu, or null outside one. */
internal val LocalLongPressClaim = staticCompositionLocalOf<LongPressClaim?> { null }

/** Clears [claim] before each press reaches the content, and again once the press ends. */
internal fun Modifier.resetPerPress(claim: LongPressClaim): Modifier = pointerInput(claim) {
    awaitPointerEventScope {
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            val isFirstPress = event.type == PointerEventType.Press && event.changes.size == 1
            if (isFirstPress || event.changes.none { it.pressed }) claim.taken = false
        }
    }
}

/** Takes the long press of a finger or a stylus on this element. A mouse shows a tooltip by hovering instead. */
@Composable
internal fun Modifier.claimLongPress(): Modifier {
    val claim = LocalLongPressClaim.current ?: return this
    return pointerInput(claim) {
        awaitEachGesture {
            // The initial pass goes from the surface inwards, so this comes after the surface's reset.
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            if (down.type != PointerType.Mouse) claim.taken = true
        }
    }
}

/**
 * Lets the small things in [content] answer only the touches on them, in a [ClickableSurface] with a context menu.
 * Compose widens a small touch target to 48 dp, so a value would take the long presses on the title above it.
 */
@Composable
internal fun KeepTouchesInside(content: @Composable () -> Unit) {
    if (LocalLongPressClaim.current == null) return content()
    val base = LocalViewConfiguration.current
    val exact = remember(base) {
        object : ViewConfiguration by base {
            override val minimumTouchTargetSize: DpSize = DpSize.Zero
        }
    }
    CompositionLocalProvider(LocalViewConfiguration provides exact, content = content)
}
