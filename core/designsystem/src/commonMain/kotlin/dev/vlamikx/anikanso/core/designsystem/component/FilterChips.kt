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
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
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

/** A filter that is one of [options]. Picking one applies it at once. The rest is as for [FilterMenuChip]. */
@Composable
fun <T> SingleChoiceFilter(
    icon: AppIcons,
    name: String,
    value: String?,
    options: ImmutableList<T>,
    selected: T,
    onSelect: (T) -> Unit,
    label: @Composable (T) -> String,
    modifier: Modifier = Modifier,
) {
    FilterMenuChip(icon, name, value, modifier) { close ->
        options.forEach { option ->
            val isSelected = option == selected
            DropdownMenuItem(
                text = { Text(label(option)) },
                onClick = {
                    close()
                    onSelect(option)
                },
                modifier = Modifier.semantics {
                    role = Role.RadioButton
                    this.selected = isSelected
                },
                trailingIcon = if (isSelected) {
                    { Icon(AppIcons.Done.painter(), contentDescription = null) }
                } else {
                    null
                },
            )
        }
    }
}

/**
 * A filter that is any number of [options]. They are ticked one after another, and [onApply] gets them all when the menu
 * closes, unless they are the [selected] ones still. Without options it is disabled. The rest is as for [FilterMenuChip].
 */
@Composable
fun <T> MultiChoiceFilter(
    icon: AppIcons,
    name: String,
    value: String?,
    options: ImmutableList<T>,
    selected: Set<T>,
    onApply: (Set<T>) -> Unit,
    label: @Composable (T) -> String,
    modifier: Modifier = Modifier,
) {
    var ticked by remember(selected) { mutableStateOf(selected) }
    FilterMenuChip(
        icon = icon,
        name = name,
        value = value,
        modifier = modifier,
        enabled = options.isNotEmpty(),
        onClose = { if (ticked != selected) onApply(ticked) },
    ) {
        options.forEach { option ->
            val isTicked = option in ticked
            DropdownMenuItem(
                text = { Text(label(option)) },
                onClick = { ticked = if (isTicked) ticked - option else ticked + option },
                modifier = Modifier.semantics {
                    role = Role.Checkbox
                    toggleableState = ToggleableState(isTicked)
                },
                leadingIcon = { Checkbox(checked = isTicked, onCheckedChange = null) },
            )
        }
    }
}

/**
 * A chip that opens the [menu] of one filter. It shows the filter's [icon] and [name], or once it is set its [value]
 * alone, with both words in the tooltip and for a screen reader. [value] is null while the filter isn't set.
 *
 * [menu] may close itself, and [onClose] runs whenever it closes.
 */
@Composable
fun FilterMenuChip(
    icon: AppIcons,
    name: String,
    value: String?,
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
    val isSet = value != null
    Box(modifier) {
        ControlHint(if (value == null) name else stringResource(Res.string.filter_with_value, name, value)) { hint ->
            FilterChip(
                selected = isSet,
                onClick = { open = true },
                label = {
                    Text(
                        text = value ?: name,
                        modifier = Modifier.widthIn(max = MaxValueWidth).clearAndSetSemantics {},
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                // Material makes it a checkbox, and it opens a menu.
                modifier = hint.pointerHoverIcon(PointerIcon.Hand).semantics { role = Role.DropdownList },
                enabled = enabled,
                leadingIcon = { ChipIcon(icon, filled = isSet) },
                trailingIcon = { ChipIcon(AppIcons.OpenDropdown) },
            )
        }
        DropdownMenu(expanded = open, onDismissRequest = close) { menu(close) }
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
            icon = AppIcons.Country,
            name = "Country",
            value = "Japan".takeIf { isSet },
            options = persistentListOf("Japan"),
            selected = "Japan",
            onSelect = {},
            label = { it },
        )
        MultiChoiceFilter(
            icon = AppIcons.GenresAndTags,
            name = "Genres & tags",
            value = null,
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
        icon = AppIcons.Format,
        name = "Format",
        value = value,
        options = persistentListOf("TV"),
        selected = emptySet(),
        onApply = {},
        label = { it },
    )
}
