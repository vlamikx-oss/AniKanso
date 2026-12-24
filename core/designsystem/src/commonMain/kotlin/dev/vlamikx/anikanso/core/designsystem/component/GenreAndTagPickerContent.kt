// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import dev.vlamikx.anikanso.core.designsystem.generated.resources.Res
import dev.vlamikx.anikanso.core.designsystem.generated.resources.clear_filters_short
import dev.vlamikx.anikanso.core.designsystem.generated.resources.picker_done
import dev.vlamikx.anikanso.core.designsystem.generated.resources.picker_exclude
import dev.vlamikx.anikanso.core.designsystem.generated.resources.picker_excluded
import dev.vlamikx.anikanso.core.designsystem.generated.resources.picker_filter_genres
import dev.vlamikx.anikanso.core.designsystem.generated.resources.picker_filter_tags
import dev.vlamikx.anikanso.core.designsystem.generated.resources.picker_genres
import dev.vlamikx.anikanso.core.designsystem.generated.resources.picker_genres_and_tags
import dev.vlamikx.anikanso.core.designsystem.generated.resources.picker_hint
import dev.vlamikx.anikanso.core.designsystem.generated.resources.picker_include
import dev.vlamikx.anikanso.core.designsystem.generated.resources.picker_included
import dev.vlamikx.anikanso.core.designsystem.generated.resources.picker_no_matches
import dev.vlamikx.anikanso.core.designsystem.generated.resources.picker_tags
import dev.vlamikx.anikanso.core.designsystem.generated.resources.picker_turn_off
import dev.vlamikx.anikanso.core.designsystem.icon.AppIcons
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import org.jetbrains.compose.resources.stringResource

/**
 * What the sheet and the dialog of a [GenreAndTagPicker] have in them. A dialog has nothing to drag, so [onDone] gives it
 * a button that closes it.
 */
@Composable
internal fun PickerContent(
    state: GenreAndTagPickerState,
    options: GenreAndTagOptions?,
    hasTags: Boolean,
    modifier: Modifier = Modifier,
    onDone: (() -> Unit)? = null,
    instead: (@Composable () -> Unit)? = null,
) {
    val showsTags = hasTags && state.showsTags
    Column(modifier) {
        PickerHeader(
            title = stringResource(if (hasTags) Res.string.picker_genres_and_tags else Res.string.picker_genres),
            onClear = {
                state.genres = Picks()
                state.tags = Picks()
            }.takeUnless { state.genres.isEmpty && state.tags.isEmpty },
            onDone = onDone,
        )
        if (hasTags) PickerTabs(showsTags, onPick = { state.showsTags = it })
        if (options == null && instead != null) {
            instead()
            return@Column
        }
        val placeholder =
            stringResource(if (showsTags) Res.string.picker_filter_tags else Res.string.picker_filter_genres)
        val field = @Composable { NameFilter(state.filter, placeholder) }
        val fieldStays = isHighEnoughForField()
        if (fieldStays) field()
        // Each tab scrolls on its own.
        key(showsTags) {
            val list = rememberLazyListState()
            LaunchedEffect(list) {
                snapshotFlow { state.filter.text.toString() }.collect { if (it.isNotEmpty()) list.scrollToItem(0) }
            }
            LazyColumn(
                modifier = Modifier.fillMaxWidth().weight(1f),
                state = list,
                contentPadding = PaddingValues(bottom = AniKansoTheme.spacing.medium),
            ) {
                if (!fieldStays) item { field() }
                when {
                    options == null -> item { LoadingNames() }

                    showsTags -> names(options.tags, state.filter, state.tags) { state.tags = state.tags.cycle(it) }

                    else -> names(options.genres.asGroup(), state.filter, state.genres) {
                        state.genres = state.genres.cycle(it)
                    }
                }
            }
        }
    }
}

@Composable
private fun PickerHeader(title: String, onClear: (() -> Unit)?, onDone: (() -> Unit)?) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            // As tall with the buttons as without them.
            .heightIn(min = 48.dp)
            .padding(start = AniKansoTheme.spacing.large, end = AniKansoTheme.spacing.small),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.titleLarge)
        if (onClear != null) ClearPicksButton(onClear)
        if (onDone != null) HeaderButton(stringResource(Res.string.picker_done), onDone)
    }
}

/** The button goes away with the picks. The keyboard moves on first, or it would lose its place in the picker. */
@Composable
private fun ClearPicksButton(onClick: () -> Unit) {
    val focus = LocalFocusManager.current
    var isFocused by remember { mutableStateOf(false) }
    HeaderButton(
        label = stringResource(Res.string.clear_filters_short),
        onClick = {
            // Not after a tap, which would open the on-screen keyboard on the field.
            if (isFocused) focus.moveFocus(FocusDirection.Next)
            onClick()
        },
        modifier = Modifier.onFocusChanged { isFocused = it.isFocused },
    )
}

@Composable
private fun HeaderButton(label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    TextButton(onClick = onClick, modifier = modifier.pointerHoverIcon(PointerIcon.Hand)) { Text(label) }
}

@Composable
private fun PickerTabs(showsTags: Boolean, onPick: (showTags: Boolean) -> Unit) {
    // The colour is that of the sheet or the dialog under it.
    SecondaryTabRow(selectedTabIndex = if (showsTags) 1 else 0, containerColor = Color.Transparent) {
        PickerTab(stringResource(Res.string.picker_genres), selected = !showsTags, onClick = { onPick(false) })
        PickerTab(stringResource(Res.string.picker_tags), selected = showsTags, onClick = { onPick(true) })
    }
}

@Composable
private fun PickerTab(name: String, selected: Boolean, onClick: () -> Unit) {
    Tab(
        selected = selected,
        onClick = onClick,
        modifier = Modifier.pointerHoverIcon(PointerIcon.Hand),
        text = { Text(name) },
        unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun NameFilter(text: TextFieldState, placeholder: String) {
    val field = remember { FocusRequester() }
    TextField(
        state = text,
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = AniKansoTheme.spacing.medium,
                top = AniKansoTheme.spacing.medium,
                end = AniKansoTheme.spacing.medium,
                bottom = AniKansoTheme.spacing.small,
            )
            .focusRequester(field)
            .semantics { contentDescription = placeholder },
        placeholder = { Text(placeholder, Modifier.clearAndSetSemantics {}, maxLines = 1) },
        leadingIcon = { Icon(AppIcons.Search.painter(), contentDescription = null) },
        trailingIcon = if (text.text.isEmpty()) {
            null
        } else {
            {
                ClearButton(
                    onClick = {
                        text.clearText()
                        // The button is gone with the text.
                        field.requestFocus()
                    },
                )
            }
        },
        keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Done),
        lineLimits = TextFieldLineLimits.SingleLine,
        shape = CircleShape,
        colors = TextFieldDefaults.colors(
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
        ),
    )
}

/** The names of [groups] that have the text of [filter] in them, under the heading of each group. */
private fun LazyListScope.names(
    groups: ImmutableList<TagGroup>,
    filter: TextFieldState,
    picks: Picks,
    onClick: (String) -> Unit,
) {
    val text = filter.text.trim()
    val matches = groups
        .map { group ->
            group.copy(tags = group.tags.filter { it.contains(text, ignoreCase = true) }.toImmutableList())
        }
        .filter { it.tags.isNotEmpty() }
    if (matches.isEmpty()) {
        item { StateMessage(AppIcons.Search, stringResource(Res.string.picker_no_matches)) }
        return
    }
    item { ClickHint() }
    items(matches, key = { it.name }) { group -> NameGroup(group, picks, onClick) }
}

private fun ImmutableList<String>.asGroup() = persistentListOf(TagGroup(name = "", tags = this))

/** A screen reader hears what a click does at each name instead. */
@Composable
private fun ClickHint() {
    Text(
        text = stringResource(Res.string.picker_hint),
        modifier = Modifier
            .padding(horizontal = AniKansoTheme.spacing.large, vertical = AniKansoTheme.spacing.small)
            .clearAndSetSemantics {},
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.labelMedium,
    )
}

@Composable
private fun NameGroup(group: TagGroup, picks: Picks, onClick: (String) -> Unit) {
    Column {
        if (group.name.isNotEmpty()) {
            Text(
                text = group.name,
                modifier = Modifier
                    .padding(horizontal = AniKansoTheme.spacing.large, vertical = AniKansoTheme.spacing.small)
                    .semantics { heading() },
                style = MaterialTheme.typography.titleSmall,
            )
        }
        FlowRow(
            modifier = Modifier.padding(horizontal = AniKansoTheme.spacing.medium),
            horizontalArrangement = Arrangement.spacedBy(AniKansoTheme.spacing.small),
        ) {
            group.tags.forEach { name ->
                NameChip(name, name in picks.included, name in picks.excluded, onClick = { onClick(name) })
            }
        }
    }
}

@Composable
private fun NameChip(name: String, included: Boolean, excluded: Boolean, onClick: () -> Unit) {
    val state = when {
        included -> stringResource(Res.string.picker_included)
        excluded -> stringResource(Res.string.picker_excluded)
        else -> null
    }
    val next = stringResource(
        when {
            included -> Res.string.picker_exclude
            excluded -> Res.string.picker_turn_off
            else -> Res.string.picker_include
        },
    )
    val colors = MaterialTheme.colorScheme
    FilterChip(
        selected = included || excluded,
        onClick = onClick,
        label = { Text(name) },
        modifier = Modifier.pointerHoverIcon(PointerIcon.Hand).semantics {
            // Material makes it a checkbox, which has two states only.
            role = Role.Button
            if (state != null) stateDescription = state
            onClick(label = next, action = null)
        },
        leadingIcon = when {
            included -> ({ ChipSign(AppIcons.Increase) })
            excluded -> ({ ChipSign(AppIcons.Decrease) })
            else -> null
        },
        colors = if (excluded) {
            FilterChipDefaults.filterChipColors(
                selectedContainerColor = colors.errorContainer,
                selectedLabelColor = colors.onErrorContainer,
                selectedLeadingIconColor = colors.onErrorContainer,
            )
        } else {
            FilterChipDefaults.filterChipColors()
        },
    )
}

@Composable
private fun ChipSign(icon: AppIcons) {
    Icon(icon.painter(), contentDescription = null, Modifier.size(FilterChipDefaults.IconSize))
}

/** Blocks in the shape of the names. A screen reader hears that something is loading, once. */
@Composable
private fun LoadingNames() {
    FlowRow(
        modifier = Modifier
            .fillMaxSize()
            .padding(AniKansoTheme.spacing.medium)
            .clearAndSetSemantics { progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate },
        horizontalArrangement = Arrangement.spacedBy(AniKansoTheme.spacing.small),
        verticalArrangement = Arrangement.spacedBy(AniKansoTheme.spacing.medium),
    ) {
        repeat(PLACEHOLDERS) { index ->
            Placeholder(
                Modifier.size(PlaceholderWidths[index % PlaceholderWidths.size], FilterChipDefaults.Height),
                FilterChipDefaults.shape,
            )
        }
    }
}

/** About as many as there are genres. */
private const val PLACEHOLDERS = 18

private val PlaceholderWidths = listOf(76.dp, 100.dp, 84.dp, 72.dp, 116.dp)
