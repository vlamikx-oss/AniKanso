// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.Res
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.no_score
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.no_score_mark
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

/** The score as a number to type over, beside a slider for it. */
@Composable
internal fun HundredPoints(picks: NumberPicks, name: String, onPick: (Int) -> Unit) {
    val score = picks.shown
    val text = rememberNumberText(picks, score.asText())

    fun pick(value: Int) {
        text.set(value.takeIf { it > 0 }.asText())
        onPick(value)
    }
    Row(
        horizontalArrangement = Arrangement.spacedBy(AniKansoTheme.spacing.medium),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        NumberField(
            text = text,
            name = name,
            input = NumberInput.Whole,
            onDone = { pick(text.typed.toIntOrNull()?.coerceAtMost(MAX_SCORE) ?: score ?: 0) },
        )
        ScoreSlider(
            score = score,
            range = 0..MAX_SCORE,
            name = name,
            onSlide = { text.set(it.toString()) },
            onPick = ::pick,
        )
    }
}

/** A slider that stops at 1 to 10, beside the number it is at. */
@Composable
internal fun TenPoints(score: Int?, name: String, onPick: (Int) -> Unit) {
    // While it is on its way.
    var slid by remember { mutableStateOf<Int?>(null) }
    val shown = slid ?: score
    Row(
        horizontalArrangement = Arrangement.spacedBy(AniKansoTheme.spacing.small),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = shown?.toString() ?: stringResource(Res.string.no_score_mark),
            // The slider says it.
            modifier = Modifier.widthIn(min = TenPointsTextWidth).clearAndSetSemantics {},
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.titleLarge,
        )
        ScoreSlider(
            score = score,
            range = 1..TEN_POINTS,
            name = name,
            onSlide = { slid = it },
            onPick = {
                slid = null
                onPick(it)
            },
        )
    }
}

/**
 * A slider over the [range], which has a stop at each number of a short one. [onSlide] gets each whole number on the
 * way, and [onPick] the one where it is let go, which can be the [score] it was at.
 */
@Composable
private fun RowScope.ScoreSlider(
    score: Int?,
    range: IntRange,
    name: String,
    onSlide: (Int) -> Unit,
    onPick: (Int) -> Unit,
) {
    val start = (score ?: range.first).coerceIn(range).toFloat()
    val slider = remember {
        val between = if (range.last <= TEN_POINTS) range.last - range.first - 1 else 0
        SliderState(start, between, range.first.toFloat()..range.last.toFloat())
    }
    var sliding by remember { mutableStateOf(false) }
    SideEffect(start) { if (!sliding) slider.value = start }

    val finish by rememberUpdatedState {
        sliding = false
        onPick(slider.value.roundToInt())
    }
    // Closing the sheet with an arrow key still down keeps the score.
    DisposableEffect(Unit) { onDispose { if (sliding) finish() } }

    // A score of 0 shows out of 10 for less than one point, where the slider has no stop.
    val shown = if (sliding) slider.value.roundToInt() else score
    val state = shown?.toString() ?: stringResource(Res.string.no_score)
    Slider(
        state = slider,
        onValueChange = {
            sliding = true
            slider.value = it.roundToInt().toFloat()
            onSlide(slider.value.roundToInt())
        },
        modifier = Modifier
            .weight(1f)
            .semantics {
                contentDescription = name
                stateDescription = state
            }
            // Another control gets the end of a held key.
            .onFocusChanged { if (!it.isFocused && sliding && !slider.isDragging) finish() }
            .pointerHoverIcon(PointerIcon.Hand),
        onValueChangeFinished = { finish() },
    )
}

/** The [number] of the [picks] as text. A score from elsewhere, such as a Sync, leaves what is being typed. */
@Composable
internal fun rememberNumberText(picks: NumberPicks, number: String): NumberText {
    val text = remember { NumberText(number) }
    SideEffect(number) { if (picks.isPicked) text.set(number) else text.setUnlessTyping(number) }
    return text
}

private fun Int?.asText(): String = this?.toString().orEmpty()

private val TenPointsTextWidth = 44.dp
private const val TEN_POINTS = 10
