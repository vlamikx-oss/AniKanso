// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.presentation

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue

/** The text of a [NumberField]: a number that was set, or what is typed over it. */
@Stable
internal class NumberText(number: String) {

    val state = TextFieldState(number)
    val typed: String get() = state.text.toString()
    val isTyping: Boolean get() = typed != number

    /** Goes up each time a number is set. */
    var revision by mutableIntStateOf(0)
        private set

    private var number = number

    fun set(number: String) {
        this.number = number
        if (typed != number) state.setTextAndPlaceCursorAtEnd(number)
        revision++
    }

    /** Sets [number], unless another one is being typed. */
    fun setUnlessTyping(number: String) {
        if (!isTyping) set(number)
    }
}
