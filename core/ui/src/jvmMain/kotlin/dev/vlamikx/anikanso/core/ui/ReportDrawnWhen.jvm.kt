// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.flow.first

/**
 * What runs when a screen reports that it is drawn. The desktop shell provides it. It runs again when that screen comes
 * back, so whoever needs only the first report has to remember it.
 */
val LocalOnDrawn = staticCompositionLocalOf<() -> Unit> { {} }

@Composable
actual fun ReportDrawnWhen(predicate: () -> Boolean) {
    val currentPredicate by rememberUpdatedState(predicate)
    val onDrawn by rememberUpdatedState(LocalOnDrawn.current)
    LaunchedEffect(Unit) {
        snapshotFlow { currentPredicate() }.first { it }
        // The frame is composed, laid out and drawn after this callback. The next one starts only once it was.
        withFrameNanos { }
        withFrameNanos { }
        onDrawn()
    }
}
