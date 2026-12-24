// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import dev.vlamikx.anikanso.core.designsystem.component.ControlHint
import dev.vlamikx.anikanso.core.designsystem.icon.AppIcons
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.model.ScoreFormat
import dev.vlamikx.anikanso.core.resources.generated.resources.score_decimal
import dev.vlamikx.anikanso.core.ui.media.smileyOf
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.Res
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.one_less
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.one_more
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.out_of_ten
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.stars
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt
import dev.vlamikx.anikanso.core.resources.generated.resources.Res as SharedRes

/**
 * The control of a Score [format], with the score [shown] in it, or null for none. A screen reader calls it [name].
 * [onPick] gets each score that differs from the one before, once a drag, a held key or typing ends. [brief] leaves out the
 * "/ 10", where a control above has it.
 */
@Composable
internal fun ScoreControl(
    format: ScoreFormat,
    shown: Double?,
    name: String,
    onPick: (Double) -> Unit,
    brief: Boolean = false,
) {
    // The controls count in whole numbers, which are tenths where the format has those.
    val perPoint = if (format == ScoreFormat.POINT_10_DECIMAL) TENTHS else 1
    val stored = shown?.let { (it * perPoint).roundToInt() }
    val picks = remember(format) { ScorePicks(stored) }
    SideEffect(stored) { picks.onStored(stored) }

    val score = picks.shown
    val pick: (Int) -> Unit = { if (picks.pick(it)) onPick(it / perPoint.toDouble()) }
    when (format) {
        ScoreFormat.POINT_100 -> HundredPoints(score, name, pick)
        ScoreFormat.POINT_10_DECIMAL -> TenPointsWithTenths(score, name, brief, pick)
        ScoreFormat.POINT_10 -> TenPoints(score, name, pick)
        ScoreFormat.POINT_5 -> Stars(score, pick)
        ScoreFormat.POINT_3 -> Smileys(score, pick)
    }
}

/** − and + by a whole point around the number, whose tenths can be typed. [score] is in tenths, and so is what is picked. */
@Composable
private fun TenPointsWithTenths(score: Int?, name: String, brief: Boolean, onPick: (Int) -> Unit) {
    val separator = decimalSeparator()
    val text = remember { TextFieldState(score.tenthsAsText(separator)) }
    SideEffect(score, separator) { text.setTextAndPlaceCursorAtEnd(score.tenthsAsText(separator)) }

    // Read when it is needed: what was typed last may not have been drawn yet.
    fun typed() = text.text.toString().replace(',', '.').toDoubleOrNull()?.let {
        (it * TENTHS).roundToInt()
    }?.coerceAtMost(MAX_SCORE)

    fun pick(value: Int) {
        text.setTextAndPlaceCursorAtEnd(value.takeIf { it > 0 }.tenthsAsText(separator))
        onPick(value)
    }

    @Composable
    fun Step(icon: AppIcons, hint: String, by: Int) {
        val from = typed() ?: 0
        ControlHint(hint) { label ->
            FilledTonalIconButton(
                onClick = { pick(((typed() ?: 0) + by).coerceIn(0, MAX_SCORE)) },
                modifier = label.pointerHoverIcon(PointerIcon.Hand),
                enabled = if (by < 0) from > 0 else from < MAX_SCORE,
            ) {
                Icon(icon.painter(), contentDescription = null)
            }
        }
    }
    // With large text, the last part moves to a second line.
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(AniKansoTheme.spacing.extraSmall),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Step(AppIcons.Decrease, stringResource(Res.string.one_less, name), by = -TENTHS)
        NumberField(text, name, NumberInput.Tenths, onDone = { pick(typed() ?: score ?: 0) })
        Step(AppIcons.Increase, stringResource(Res.string.one_more, name), by = TENTHS)
        if (!brief) {
            Text(
                text = stringResource(Res.string.out_of_ten),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.titleMedium,
            )
        }
    }
}

@Composable
private fun Stars(score: Int?, onPick: (Int) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(Modifier.selectableGroup()) {
        for (star in 1..FIVE_STARS) {
            Option(
                hint = pluralStringResource(Res.plurals.stars, star, star),
                selected = star == score,
                onClick = { onPick(star) },
                size = DpSize(48.dp, 48.dp),
            ) {
                val filled = star <= (score ?: 0)
                Icon(
                    painter = AppIcons.OwnScore.painter(filled),
                    contentDescription = null,
                    modifier = Modifier.size(StarSize),
                    tint = if (filled) colors.primary else colors.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun Smileys(score: Int?, onPick: (Int) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(Modifier.selectableGroup(), Arrangement.spacedBy(AniKansoTheme.spacing.small)) {
        for (smiley in 1..THREE_SMILEYS) {
            val (icon, word) = smileyOf(smiley)
            val selected = smiley == score
            Option(
                hint = stringResource(word),
                selected = selected,
                onClick = { onPick(smiley) },
                size = DpSize(64.dp, 52.dp),
                shape = MaterialTheme.shapes.large,
                color = if (selected) colors.primaryContainer else colors.surfaceContainerHighest,
            ) {
                Icon(
                    painter = icon.painter(filled = selected),
                    contentDescription = null,
                    modifier = Modifier.size(SmileySize),
                    tint = if (selected) colors.onPrimaryContainer else colors.onSurfaceVariant,
                )
            }
        }
    }
}

/** One of a few scores to pick from, drawn as [content] and named by [hint]. */
@Composable
private fun Option(
    hint: String,
    selected: Boolean,
    onClick: () -> Unit,
    size: DpSize,
    shape: Shape = CircleShape,
    color: Color = Color.Transparent,
    content: @Composable () -> Unit,
) {
    ControlHint(hint) { label ->
        Surface(
            selected = selected,
            onClick = onClick,
            modifier = label.semantics { role = Role.RadioButton }.pointerHoverIcon(PointerIcon.Hand),
            shape = shape,
            color = color,
        ) {
            Box(Modifier.size(size), Alignment.Center) { content() }
        }
    }
}

/** The one between a number and its tenths in the app's language. */
@Composable
private fun decimalSeparator(): String = stringResource(SharedRes.string.score_decimal, 0, 0).trim('0')

/** "8", or "8.5" where there are tenths. */
private fun Int?.tenthsAsText(separator: String): String = when {
    this == null -> ""
    this % TENTHS == 0 -> (this / TENTHS).toString()
    else -> "${this / TENTHS}$separator${this % TENTHS}"
}

private val StarSize = 28.dp
private val SmileySize = 32.dp

/** Out of 100, and out of 10 in tenths. */
internal const val MAX_SCORE = 100
private const val TENTHS = 10
private const val FIVE_STARS = 5
private const val THREE_SMILEYS = 3
