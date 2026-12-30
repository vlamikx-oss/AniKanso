// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.presentation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import dev.vlamikx.anikanso.core.model.ScoreFormat
import kotlinx.coroutines.delay
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.seconds

/**
 * The number a control shows, a score or a count: the stored one, or what was picked since. Picks can come faster than
 * they are stored, and then an older one that arrives must not take the control back. It counts in whole numbers, which
 * are tenths where the Score format has those. Null is no score, or a count of 0.
 */
@Stable
internal class NumberPicks(stored: Int?, private val perPoint: Int) {

    var shown by mutableStateOf(stored)
        private set

    /** Whether [shown] was picked here, and isn't from elsewhere. */
    var isPicked = false
        private set

    /** Those that haven't been seen stored yet, in order. */
    private val waiting = mutableListOf<Int?>()

    /** Shows [value], where 0 is the same as null. When that is another number than before, [onPick] gets it in points. */
    fun pick(value: Int, onPick: (Double) -> Unit) {
        val picked = value.takeIf { it > 0 }
        if (picked == shown) return
        show(picked, isPicked = true)
        waiting += picked
        onPick(value / perPoint.toDouble())
    }

    /** The number is [stored] now: a pick from here, or a change from elsewhere, which shows at once. */
    fun onStored(stored: Int?) {
        val index = waiting.indexOf(stored)
        // Not every pick is seen: when two are stored at once, only the later one is.
        if (index < 0) waiting.clear() else waiting.subList(0, index + 1).clear()
        if (waiting.isEmpty()) settle(stored)
    }

    /** Waits for no pick any more: one that was stored unseen, or failed to be, must not hide a later number. */
    fun settle(stored: Int?) {
        waiting.clear()
        if (stored != shown) show(stored, isPicked = false)
    }

    private fun show(score: Int?, isPicked: Boolean) {
        this.isPicked = isPicked
        shown = score
    }
}

/** The picks for a score that is stored as [stored], in points of the [format]. */
@Composable
internal fun rememberScorePicks(format: ScoreFormat, stored: Double?): NumberPicks {
    val perPoint = if (format == ScoreFormat.POINT_10_DECIMAL) TENTHS else 1
    return key(format) { rememberNumberPicks(stored?.let { (it * perPoint).roundToInt() }, perPoint) }
}

/** The picks for a [stored] number, with this many [perPoint]. */
@Composable
internal fun rememberNumberPicks(stored: Int?, perPoint: Int = 1): NumberPicks {
    val picks = remember(perPoint) { NumberPicks(stored, perPoint) }
    SideEffect(stored) { picks.onStored(stored) }

    val latest by rememberUpdatedState(stored)
    LaunchedEffect(picks, picks.shown) {
        delay(LongestSave)
        picks.settle(latest)
    }
    return picks
}

/** Far more than storing a pick takes. */
private val LongestSave = 2.seconds
internal const val TENTHS = 10
