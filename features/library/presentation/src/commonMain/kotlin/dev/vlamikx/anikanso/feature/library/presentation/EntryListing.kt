// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.vlamikx.anikanso.core.designsystem.component.ControlHint
import dev.vlamikx.anikanso.core.designsystem.icon.AppIcons
import dev.vlamikx.anikanso.core.designsystem.motion.Appearing
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.feature.library.domain.CustomListChoice
import dev.vlamikx.anikanso.feature.library.domain.ListingChange
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.Res
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.custom_lists
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.hide
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.hide_hint
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.only_in_search
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.only_you
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.private_entry
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.private_hint
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.remove
import kotlinx.collections.immutable.ImmutableList
import org.jetbrains.compose.resources.stringResource

/** Where the entry shows: its Custom lists, and then Hide, Private and Remove in one row, with what the first two mean. */
@Composable
internal fun ListingRows(
    state: ListingState,
    onChange: (ListingChange) -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.padding(start = RowStartPadding)) {
        if (state.customLists.isNotEmpty()) CustomListChips(state.customLists, onChange)
        // A narrow row, or one with large text, has Remove under the others, still at its end.
        FlowRow(
            // The button has a margin of its own, so that its word ends where the fields do.
            modifier = Modifier.fillMaxWidth().padding(end = AniKansoTheme.spacing.small),
            horizontalArrangement = Arrangement.spacedBy(AniKansoTheme.spacing.small),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            if (state.canHide) {
                ToggleChip(
                    icon = AppIcons.Hide,
                    word = stringResource(Res.string.hide),
                    hint = stringResource(Res.string.hide_hint),
                    checked = state.hidden,
                    onClick = { onChange(ListingChange.Hidden(!state.hidden)) },
                )
            }
            ToggleChip(
                icon = AppIcons.Private,
                word = stringResource(Res.string.private_entry),
                hint = stringResource(Res.string.private_hint),
                checked = state.private,
                onClick = { onChange(ListingChange.Private(!state.private)) },
            )
            Row(Modifier.weight(1f), Arrangement.End) { RemoveButton(onRemove) }
        }
        Appearing(state.onlyInSearch) { Meaning(stringResource(Res.string.only_in_search)) }
        Appearing(state.private) { Meaning(stringResource(Res.string.only_you)) }
    }
}

/** Each of the [lists] as a chip, on as many lines as they need, so that all that the entry is in are in sight. */
@Composable
private fun CustomListChips(lists: ImmutableList<CustomListChoice>, onChange: (ListingChange) -> Unit) {
    Row(Modifier.padding(end = RowEndPadding)) {
        RowIcon(
            icon = AppIcons.CustomLists,
            hint = stringResource(Res.string.custom_lists),
            modifier = Modifier.width(IconColumn).padding(top = IconTop),
        )
        FlowRow(Modifier.weight(1f), Arrangement.spacedBy(AniKansoTheme.spacing.small)) {
            for ((name, isIn) in lists) {
                CustomListChip(name, isIn, onClick = { onChange(ListingChange.CustomList(name, !isIn)) })
            }
        }
    }
}

/** The check makes room for itself as the entry gets into the list called [name], and goes the same way. */
@Composable
private fun CustomListChip(name: String, isIn: Boolean, onClick: () -> Unit) = FilterChip(
    selected = isIn,
    onClick = onClick,
    label = {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Appearing(isIn) { ChipIcon(AppIcons.Done, Modifier.padding(end = AniKansoTheme.spacing.small)) }
            Text(name, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    },
    modifier = Modifier.pointerHoverIcon(PointerIcon.Hand),
)

/** An [icon] and a [word] that are on or off. The [hint] says more than the word. */
@Composable
private fun ToggleChip(icon: AppIcons, word: String, hint: String, checked: Boolean, onClick: () -> Unit) {
    ControlHint(hint) { label ->
        FilterChip(
            selected = checked,
            onClick = onClick,
            label = { Text(word, Modifier.clearAndSetSemantics {}, maxLines = 1) },
            modifier = label.pointerHoverIcon(PointerIcon.Hand),
            leadingIcon = { ChipIcon(icon, filled = checked) },
        )
    }
}

@Composable
private fun ChipIcon(icon: AppIcons, modifier: Modifier = Modifier, filled: Boolean = false) =
    Icon(icon.painter(filled), contentDescription = null, modifier.size(FilterChipDefaults.IconSize))

/** What a toggle that is on does, under the row. */
@Composable
private fun Meaning(text: String) = Text(
    text = text,
    modifier = Modifier.padding(top = AniKansoTheme.spacing.extraSmall),
    color = MaterialTheme.colorScheme.onSurfaceVariant,
    style = MaterialTheme.typography.bodySmall,
)

@Composable
private fun RemoveButton(onClick: () -> Unit) {
    TextButton(
        onClick = onClick,
        modifier = Modifier.pointerHoverIcon(PointerIcon.Hand),
        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
    ) {
        Icon(AppIcons.Delete.painter(), contentDescription = null, Modifier.size(ButtonDefaults.IconSize))
        Spacer(Modifier.size(ButtonDefaults.IconSpacing))
        Text(stringResource(Res.string.remove), maxLines = 1)
    }
}

/** Centres the icon of the lists on their first line, which is as tall as a finger needs. */
private val IconTop = 12.dp
