// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.designsystem.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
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
import androidx.compose.ui.unit.dp
import dev.vlamikx.anikanso.core.designsystem.generated.resources.Res
import dev.vlamikx.anikanso.core.designsystem.generated.resources.picker_exclude
import dev.vlamikx.anikanso.core.designsystem.generated.resources.picker_excluded
import dev.vlamikx.anikanso.core.designsystem.generated.resources.picker_hint
import dev.vlamikx.anikanso.core.designsystem.generated.resources.picker_include
import dev.vlamikx.anikanso.core.designsystem.generated.resources.picker_included
import dev.vlamikx.anikanso.core.designsystem.generated.resources.picker_no_matches
import dev.vlamikx.anikanso.core.designsystem.generated.resources.picker_turn_off
import dev.vlamikx.anikanso.core.designsystem.icon.AppIcons
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import org.jetbrains.compose.resources.stringResource

/** The names of [groups] that have the text of [filter] in them, under the heading of each group. */
internal fun LazyListScope.names(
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

internal fun ImmutableList<String>.asGroup() = persistentListOf(TagGroup(name = "", tags = this))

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
internal fun LoadingNames() {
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
