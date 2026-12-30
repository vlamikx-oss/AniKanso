// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.presentation

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.vlamikx.anikanso.core.designsystem.component.ControlHint
import dev.vlamikx.anikanso.core.designsystem.component.DayPicker
import dev.vlamikx.anikanso.core.designsystem.icon.AppIcons
import dev.vlamikx.anikanso.core.designsystem.motion.Swapping
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.model.PersonDate
import dev.vlamikx.anikanso.core.ui.inWords
import dev.vlamikx.anikanso.feature.library.domain.EntryChange
import dev.vlamikx.anikanso.feature.library.domain.PartialDate
import dev.vlamikx.anikanso.feature.library.domain.TrackedEntry
import dev.vlamikx.anikanso.feature.library.domain.toPartialDate
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.Res
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.clear_completed
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.clear_started
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.completed_on
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.not_completed
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.not_started
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.started_on
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** The days the [entry] was started and completed. A click on one picks another day, [today] unless one is set. */
@Composable
internal fun DateRow(
    entry: TrackedEntry,
    today: LocalDate,
    onChange: (EntryChange) -> Unit,
    modifier: Modifier = Modifier,
) {
    var picking by rememberSaveable { mutableStateOf<EntryDay?>(null) }
    val width = chipWidth()
    PairedFields(
        firstWidth = width,
        secondWidth = width,
        first = { DateChip(EntryDay.Started, entry, { picking = EntryDay.Started }, onChange) },
        second = { DateChip(EntryDay.Completed, entry, { picking = EntryDay.Completed }, onChange) },
        modifier = modifier.padding(start = RowStartPadding, end = RowEndPadding),
        rowGap = AniKansoTheme.spacing.small,
    )

    picking?.let { day ->
        val date = day.of(entry)
        DayPicker(
            opensAt = date?.firstDay(today) ?: today,
            isPicked = date == null || date.isWhole,
            onPick = {
                picking = null
                onChange(day.change(it.toPartialDate()))
            },
            onDismiss = { picking = null },
        )
    }
}

private enum class EntryDay(
    val icon: AppIcons,
    val named: StringResource,
    val empty: StringResource,
    val clear: StringResource,
    val change: (PartialDate?) -> EntryChange,
    private val get: (TrackedEntry) -> PartialDate?,
) {
    Started(
        AppIcons.StartedDate,
        Res.string.started_on,
        Res.string.not_started,
        Res.string.clear_started,
        EntryChange::Started,
        TrackedEntry::startedOn,
    ),
    Completed(
        AppIcons.CompletedDate,
        Res.string.completed_on,
        Res.string.not_completed,
        Res.string.clear_completed,
        EntryChange::Completed,
        TrackedEntry::completedOn,
    ),
    ;

    fun of(entry: TrackedEntry): PartialDate? = get(entry)
}

/** A [day] of the entry as a chip, with an × while it is set. */
@Composable
private fun DateChip(
    day: EntryDay,
    entry: TrackedEntry,
    onClick: () -> Unit,
    onChange: (EntryChange) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val date = day.of(entry)
    val words = date?.words() ?: stringResource(day.empty)
    Box(modifier, contentAlignment = Alignment.CenterEnd) {
        ControlHint(if (date == null) words else stringResource(day.named, words), Modifier.fillMaxWidth()) { label ->
            Surface(
                onClick = onClick,
                modifier = label.fillMaxWidth().semantics { role = Role.Button }.pointerHoverIcon(PointerIcon.Hand),
                shape = MaterialTheme.shapes.medium,
                color = Color.Transparent,
                border = BorderStroke(1.dp, colors.outline),
            ) {
                Row(
                    modifier = Modifier
                        .heightIn(min = ChipHeight)
                        .padding(start = ChipStart, end = if (date == null) ChipStart else ClearSize - ClearOverlap),
                    horizontalArrangement = Arrangement.spacedBy(AniKansoTheme.spacing.small),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val ink by animateColorAsState(
                        targetValue = if (date == null) colors.onSurfaceVariant else colors.onSurface,
                        animationSpec = MaterialTheme.motionScheme.defaultEffectsSpec(),
                    )
                    Icon(day.icon.painter(), null, Modifier.size(ChipIconSize), tint = colors.onSurfaceVariant)
                    // The chip's label says it.
                    Swapping(words, Modifier.weight(1f).clearAndSetSemantics {}, contentKey = { it }) {
                        Text(it, color = ink, maxLines = 1, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        }
        Swapping(date != null, Modifier.size(ClearSize), contentKey = { it.toString() }) { isSet ->
            if (isSet) ClearButton(stringResource(day.clear), onClick = { onChange(day.change(null)) })
        }
    }
}

/** The widest that a chip gets with a whole date and its ×, or with none. */
@Composable
private fun chipWidth(): Dp {
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.bodyMedium
    val density = LocalDensity.current
    val dates = (1..MONTHS).map { PartialDate(WIDE_YEAR, it, WIDE_DAY).words() }
    val empty = EntryDay.entries.map { stringResource(it.empty) }
    return remember(dates, empty, measurer, style, density) {
        fun widest(texts: List<String>) =
            with(density) { texts.maxOf { measurer.measure(it, style, maxLines = 1).size.width }.toDp() }
        maxOf(widest(dates) + ClearSize - ClearOverlap, widest(empty) + ChipStart)
    } + ChipStart + ChipIconSize + AniKansoTheme.spacing.small
}

/** What is known of it, such as "Mar 2019". */
@Composable
private fun PartialDate.words(): String = PersonDate(year, month, day).inWords() ?: day.toString()

private val PartialDate.isWhole: Boolean get() = year != null && month != null && day != null

/** The first day that it can be. AniList checks no date, so what no calendar has becomes the nearest day that one has. */
private fun PartialDate.firstDay(today: LocalDate): LocalDate {
    val firstOfMonth = LocalDate((year ?: today.year).coerceIn(1, MAX_YEAR), (month ?: 1).coerceIn(1, MONTHS), 1)
    val lastOfMonth = firstOfMonth.plus(1, DateTimeUnit.MONTH).minus(1, DateTimeUnit.DAY)
    return LocalDate(firstOfMonth.year, firstOfMonth.month, (day ?: 1).coerceIn(1, lastOfMonth.day))
}

private val ChipHeight = 48.dp
private val ChipStart = 12.dp
private val ChipIconSize = 20.dp
private val ClearSize = 48.dp

/** How far the text can go into the empty edge of the ×. */
private val ClearOverlap = 6.dp
private const val MONTHS = 12
private const val MAX_YEAR = 9_999
private const val WIDE_YEAR = 2_028
private const val WIDE_DAY = 28
