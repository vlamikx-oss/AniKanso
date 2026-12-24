// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.presentation

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * The score a control shows: the [stored] one, or what was picked since. Picks can come faster than they are stored, and
 * then an older one that arrives must not take the control back. Null is no score.
 */
@Stable
internal class ScorePicks(stored: Int?) {

    var shown by mutableStateOf(stored)
        private set

    /** Those that haven't been seen stored yet, in order. */
    private val waiting = mutableListOf<Int?>()

    /** Shows [value], where 0 is no score, and gives whether that is another score than before. */
    fun pick(value: Int): Boolean {
        val picked = value.takeIf { it > 0 }
        if (picked == shown) return false
        shown = picked
        waiting += picked
        return true
    }

    /** The score is [stored] now: a pick from here, or a change from elsewhere, which shows at once. */
    fun onStored(stored: Int?) {
        val index = waiting.indexOf(stored)
        // Not every pick is seen: when two are stored at once, only the later one is.
        if (index < 0) waiting.clear() else waiting.subList(0, index + 1).clear()
        if (waiting.isEmpty()) shown = stored
    }
}
