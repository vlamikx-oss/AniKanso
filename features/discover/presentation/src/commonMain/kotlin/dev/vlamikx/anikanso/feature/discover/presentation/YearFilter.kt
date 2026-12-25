// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.discover.presentation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusProperties
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.vlamikx.anikanso.core.designsystem.component.FilterLabel
import dev.vlamikx.anikanso.core.designsystem.component.FilterMenuChip
import dev.vlamikx.anikanso.core.designsystem.icon.AppIcons
import dev.vlamikx.anikanso.core.designsystem.preview.AniKansoPreview
import dev.vlamikx.anikanso.core.designsystem.preview.FormFactorPreviews
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.feature.discover.domain.OLDEST_SEASON_YEAR
import dev.vlamikx.anikanso.feature.discover.presentation.generated.resources.Res
import dev.vlamikx.anikanso.feature.discover.presentation.generated.resources.any
import dev.vlamikx.anikanso.feature.discover.presentation.generated.resources.filter_year
import dev.vlamikx.anikanso.feature.discover.presentation.generated.resources.year_from
import dev.vlamikx.anikanso.feature.discover.presentation.generated.resources.year_range
import dev.vlamikx.anikanso.feature.discover.presentation.generated.resources.year_since
import dev.vlamikx.anikanso.feature.discover.presentation.generated.resources.year_to
import dev.vlamikx.anikanso.feature.discover.presentation.generated.resources.year_until
import org.jetbrains.compose.resources.stringResource

/**
 * The years a title may have started in, [from] the first [to] the last, either of them open when it is null. Its menu
 * lists the years down from [newest] twice, and [onApply] gets what was picked once it closes. An end that is picked
 * beyond the other one takes that along.
 */
@Composable
internal fun YearFilter(from: Int?, to: Int?, newest: Int, onApply: (from: Int?, to: Int?) -> Unit) {
    var first by remember(from, to) { mutableStateOf(from) }
    var last by remember(from, to) { mutableStateOf(to) }
    FilterMenuChip(
        filter = FilterLabel(AppIcons.Year, stringResource(Res.string.filter_year), yearsText(from, to)),
        onClose = { if (first != from || last != to) onApply(first, last) },
    ) {
        YearLists(first, last, newest) { pickedFirst, pickedLast ->
            first = pickedFirst
            last = pickedLast
        }
    }
}

@Composable
private fun YearLists(first: Int?, last: Int?, newest: Int, onPick: (first: Int?, last: Int?) -> Unit) {
    val years = remember(newest) { listOf(null) + (newest downTo OLDEST_SEASON_YEAR) }
    Row(
        // A menu has up and down only.
        modifier = Modifier.movesFocus(LeftAndRight),
    ) {
        YearList(stringResource(Res.string.year_from), years, first, onPick = { picked ->
            onPick(picked, last?.coerceAtLeast(picked ?: OLDEST_SEASON_YEAR))
        })
        YearList(stringResource(Res.string.year_to), years, last, onPick = { picked ->
            onPick(first?.coerceAtMost(picked ?: newest), picked)
        })
    }
}

@Composable
private fun yearsText(from: Int?, to: Int?): String? = when {
    from != null && to != null ->
        if (from == to) from.toString() else stringResource(Res.string.year_range, from, to)

    from != null -> stringResource(Res.string.year_since, from)

    to != null -> stringResource(Res.string.year_until, to)

    else -> null
}

/** Moves the focus in the direction of a pressed arrow, for the [arrows] that nothing else around does it for. */
@Composable
internal fun Modifier.movesFocus(arrows: Map<Key, FocusDirection>): Modifier {
    val focusManager = LocalFocusManager.current
    return onKeyEvent { event ->
        val direction = arrows[event.key].takeIf { event.type == KeyEventType.KeyDown }
        direction != null && focusManager.moveFocus(direction)
    }
}

internal val LeftAndRight = mapOf(Key.DirectionLeft to FocusDirection.Left, Key.DirectionRight to FocusDirection.Right)

/**
 * The [years] in a list called [name], where null stands for any. It opens where the [picked] one is.
 * [rowFocus] says where the focus goes from each.
 */
@Composable
internal fun YearList(
    name: String,
    years: List<Int?>,
    picked: Int?,
    onPick: (Int?) -> Unit,
    rowFocus: FocusProperties.() -> Unit = {},
) {
    // A little above it, so that it shows that there are newer ones.
    val opened = rememberLazyListState((years.indexOf(picked) - 1).coerceAtLeast(0))
    Column {
        ListHeading(name)
        LazyColumn(
            // A menu measures its content before it is laid out, which a lazy list allows only at a fixed size.
            modifier = Modifier.size(YearListWidth, YearListHeight).selectableGroup()
                .semantics { contentDescription = name },
            state = opened,
        ) {
            items(years) { year ->
                ChoiceRow(
                    text = year?.toString() ?: stringResource(Res.string.any),
                    picked = year == picked,
                    onClick = { onPick(year) },
                    modifier = Modifier.focusProperties(rowFocus),
                )
            }
        }
    }
}

/** The name of a list of choices, above it. */
@Composable
internal fun ListHeading(text: String) {
    Text(
        text = text,
        modifier = Modifier
            .padding(horizontal = AniKansoTheme.spacing.medium, vertical = AniKansoTheme.spacing.small)
            .semantics { heading() },
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.labelLarge,
    )
}

/** One choice of a list, with a check on the [picked] one. */
@Composable
internal fun ChoiceRow(text: String, picked: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .selectable(selected = picked, onClick = onClick, role = Role.RadioButton)
            .padding(horizontal = AniKansoTheme.spacing.medium),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Box(Modifier.size(24.dp)) {
            if (picked) Icon(AppIcons.Done.painter(), contentDescription = null)
        }
    }
}

private val YearListWidth = 136.dp

/** Ends in the middle of a row, so that it shows that it scrolls. */
private val YearListHeight = 264.dp

/** What the menu has in it: a preview can't draw a menu that is open. */
@FormFactorPreviews
@Composable
internal fun YearListsPreview() {
    AniKansoPreview {
        Surface { YearLists(first = 2010, last = null, newest = 2027, onPick = { _, _ -> }) }
    }
}
