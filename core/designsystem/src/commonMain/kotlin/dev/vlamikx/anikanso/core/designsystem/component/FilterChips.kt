// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.designsystem.component

import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.vlamikx.anikanso.core.designsystem.generated.resources.Res
import dev.vlamikx.anikanso.core.designsystem.generated.resources.clear_filters
import dev.vlamikx.anikanso.core.designsystem.generated.resources.clear_filters_short
import dev.vlamikx.anikanso.core.designsystem.generated.resources.filter_with_value
import dev.vlamikx.anikanso.core.designsystem.icon.AppIcons
import dev.vlamikx.anikanso.core.designsystem.preview.AniKansoPreview
import dev.vlamikx.anikanso.core.designsystem.preview.FormFactorPreviews
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import org.jetbrains.compose.resources.stringResource

/**
 * What a list is filtered and sorted by: a row of [filters], such as a [SingleChoiceFilter], that scrolls sideways where
 * they don't fit, along with its [contentPadding]. While [onClear] isn't null, the chip "Clear" ends the row.
 */
@Composable
fun FilterRow(
    onClear: (() -> Unit)?,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
    filters: @Composable () -> Unit,
) {
    val firstFilter = remember { FocusRequester() }
    Row(
        modifier = modifier.horizontalScroll(rememberScrollState()).padding(contentPadding),
        horizontalArrangement = Arrangement.spacedBy(AniKansoTheme.spacing.small),
    ) {
        Row(
            modifier = Modifier.focusRequester(firstFilter).focusGroup(),
            horizontalArrangement = Arrangement.spacedBy(AniKansoTheme.spacing.small),
        ) {
            filters()
        }
        if (onClear != null) {
            ClearChip(
                onClick = {
                    // The chip goes away with the filters, and would take the keyboard's place with it.
                    firstFilter.requestFocus()
                    onClear()
                },
            )
        }
    }
}

/** What the chip of a filter says: its [name], and what it is set to, or a null [value] while it isn't set. */
@Immutable
data class FilterLabel(val icon: AppIcons, val name: String, val value: String?)

/** A filter that is one of [options]. Picking one applies it at once. The rest is as for [FilterMenuChip]. */
@Composable
fun <T> SingleChoiceFilter(
    filter: FilterLabel,
    options: ImmutableList<T>,
    selected: T,
    onSelect: (T) -> Unit,
    label: @Composable (T) -> String,
    modifier: Modifier = Modifier,
) {
    FilterMenuChip(filter, modifier) { close ->
        options.forEach { option ->
            SingleChoiceItem(label(option), isSelected = option == selected) {
                close()
                onSelect(option)
            }
        }
    }
}

/**
 * A filter that is any number of [options]. They are ticked one after another, and [onApply] gets them all when the menu
 * closes, unless they are the [selected] ones still. Without options it is disabled. The rest is as for [FilterMenuChip].
 */
@Composable
fun <T> MultiChoiceFilter(
    filter: FilterLabel,
    options: ImmutableList<T>,
    selected: Set<T>,
    onApply: (Set<T>) -> Unit,
    label: @Composable (T) -> String,
    modifier: Modifier = Modifier,
) {
    var ticked by remember(selected) { mutableStateOf(selected) }
    FilterMenuChip(
        filter = filter,
        modifier = modifier,
        enabled = options.isNotEmpty(),
        onClose = { if (ticked != selected) onApply(ticked) },
    ) {
        options.forEach { option ->
            val isTicked = option in ticked
            MultiChoiceItem(label(option), isTicked) { ticked = if (isTicked) ticked - option else ticked + option }
        }
    }
}

/**
 * A chip that opens the [menu] of one [filter]. It shows the filter's name, or once it is set its value alone, with
 * both in the tooltip and for a screen reader.
 *
 * [menu] may close itself, and [onClose] runs whenever it closes, also with the screen, as when the device is turned.
 */
@Composable
fun FilterMenuChip(
    filter: FilterLabel,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClose: () -> Unit = {},
    menu: @Composable ColumnScope.(close: () -> Unit) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    val close = {
        open = false
        onClose()
    }
    val currentOnClose by rememberUpdatedState(onClose)
    DisposableEffect(Unit) { onDispose { if (open) currentOnClose() } }
    Box(modifier) {
        FilterButton(filter, onClick = { open = true }, enabled = enabled)
        DropdownMenu(expanded = open, onDismissRequest = close) { menu(close) }
    }
}

/**
 * The chip of one [filter] that opens something else than a menu, such as a [GenreAndTagPicker]. It shows the filter as a
 * [FilterMenuChip] does.
 */
@Composable
fun FilterButton(filter: FilterLabel, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val (icon, name, value) = filter
    val isSet = value != null
    val hint = if (value == null) name else stringResource(Res.string.filter_with_value, name, value)
    ControlHint(hint, modifier) { label ->
        FilterChip(
            selected = isSet,
            onClick = onClick,
            label = {
                Text(
                    text = value ?: name,
                    modifier = Modifier.widthIn(max = MaxValueWidth).clearAndSetSemantics {},
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            // Material makes it a checkbox, and it opens something to pick from.
            modifier = label.pointerHoverIcon(PointerIcon.Hand).semantics { role = Role.DropdownList },
            enabled = enabled,
            leadingIcon = { ChipIcon(icon, filled = isSet) },
            trailingIcon = { ChipIcon(AppIcons.OpenDropdown) },
        )
    }
}

@Composable
private fun ClearChip(onClick: () -> Unit) {
    ControlHint(stringResource(Res.string.clear_filters)) { hint ->
        AssistChip(
            onClick = onClick,
            label = {
                Text(stringResource(Res.string.clear_filters_short), Modifier.clearAndSetSemantics {}, maxLines = 1)
            },
            modifier = hint.pointerHoverIcon(PointerIcon.Hand),
            leadingIcon = {
                Icon(AppIcons.Clear.painter(), contentDescription = null, Modifier.size(AssistChipDefaults.IconSize))
            },
        )
    }
}

@Composable
private fun ChipIcon(icon: AppIcons, filled: Boolean = false) {
    Icon(icon.painter(filled), contentDescription = null, Modifier.size(FilterChipDefaults.IconSize))
}

/** Several values may be longer than the window. The tooltip has all of them. */
private val MaxValueWidth = 200.dp

@FormFactorPreviews
@Composable
internal fun FilterChipsPreview() {
    AniKansoPreview {
        Surface {
            Column {
                PreviewFilters(isSet = false)
                PreviewFilters(isSet = true)
                // The end of the row, which a narrow window shows only after scrolling.
                FilterRow(onClear = {}, contentPadding = PaddingValues(AniKansoTheme.spacing.medium)) {
                    PreviewMultiChoice("Movie, Special, OVA, ONA, Music")
                }
            }
        }
    }
}

@Composable
private fun PreviewFilters(isSet: Boolean) {
    FilterRow(
        onClear = if (isSet) ({}) else null,
        contentPadding = PaddingValues(AniKansoTheme.spacing.medium),
    ) {
        PreviewMultiChoice("TV".takeIf { isSet })
        SingleChoiceFilter(
            filter = FilterLabel(AppIcons.Country, "Country", "Japan".takeIf { isSet }),
            options = persistentListOf("Japan"),
            selected = "Japan",
            onSelect = {},
            label = { it },
        )
        MultiChoiceFilter(
            filter = FilterLabel(AppIcons.GenresAndTags, "Genres & tags", null),
            options = persistentListOf<String>(),
            selected = emptySet(),
            onApply = {},
            label = { it },
        )
    }
}

@Composable
private fun PreviewMultiChoice(value: String?) {
    MultiChoiceFilter(
        filter = FilterLabel(AppIcons.Format, "Format", value),
        options = persistentListOf("TV"),
        selected = emptySet(),
        onApply = {},
        label = { it },
    )
}
