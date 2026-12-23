// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.presentation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import dev.vlamikx.anikanso.core.designsystem.component.ControlHint
import dev.vlamikx.anikanso.core.designsystem.icon.AppIcons
import dev.vlamikx.anikanso.core.model.ListLayout
import dev.vlamikx.anikanso.feature.library.domain.LibrarySort
import dev.vlamikx.anikanso.feature.library.domain.LibrarySortKey
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.Res
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.sort
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.sort_a_to_z
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.sort_completed
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.sort_highest_first
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.sort_last_added
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.sort_last_updated
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.sort_lowest_first
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.sort_newest_first
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.sort_oldest_first
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.sort_progress
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.sort_score
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.sort_started
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.sort_title
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.sort_z_to_a
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.switch_to_compact
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.switch_to_standard
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** The button that opens the choices of [SortChoices]. Picking one closes them. */
@Composable
internal fun SortMenu(sort: LibrarySort, onPick: (LibrarySortKey) -> Unit, modifier: Modifier = Modifier) {
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        ControlHint(stringResource(Res.string.sort)) { label ->
            IconButton(onClick = { open = true }, modifier = label.pointerHoverIcon(PointerIcon.Hand)) {
                Icon(AppIcons.Sort.painter(), contentDescription = null)
            }
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            SortChoices(
                sort = sort,
                onPick = { key ->
                    open = false
                    onPick(key)
                },
            )
        }
    }
}

/** What the rows can be sorted by. The one they are says in which direction, which picking it again turns round. */
@Composable
internal fun SortChoices(sort: LibrarySort, onPick: (LibrarySortKey) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier) {
        for (key in LibrarySortKey.entries) {
            val isSelected = key == sort.by
            DropdownMenuItem(
                text = {
                    Column {
                        Text(stringResource(key.word))
                        if (isSelected) {
                            Text(
                                text = stringResource(sort.direction),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                },
                onClick = { onPick(key) },
                modifier = Modifier.pointerHoverIcon(PointerIcon.Hand).semantics {
                    role = Role.RadioButton
                    selected = isSelected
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

/** Switches between the two list layouts. It shows and names the one that a click leads to. */
@Composable
internal fun LayoutToggle(layout: ListLayout, onPick: (ListLayout) -> Unit, modifier: Modifier = Modifier) {
    val (other, icon, hint) = when (layout) {
        ListLayout.Standard -> Triple(ListLayout.Compact, AppIcons.CompactLayout, Res.string.switch_to_compact)
        ListLayout.Compact -> Triple(ListLayout.Standard, AppIcons.StandardLayout, Res.string.switch_to_standard)
    }
    ControlHint(stringResource(hint), modifier) { label ->
        IconButton(onClick = { onPick(other) }, modifier = label.pointerHoverIcon(PointerIcon.Hand)) {
            Icon(icon.painter(), contentDescription = null)
        }
    }
}

private val LibrarySortKey.word: StringResource
    get() = when (this) {
        LibrarySortKey.LAST_UPDATED -> Res.string.sort_last_updated
        LibrarySortKey.TITLE -> Res.string.sort_title
        LibrarySortKey.SCORE -> Res.string.sort_score
        LibrarySortKey.PROGRESS -> Res.string.sort_progress
        LibrarySortKey.LAST_ADDED -> Res.string.sort_last_added
        LibrarySortKey.STARTED -> Res.string.sort_started
        LibrarySortKey.COMPLETED -> Res.string.sort_completed
    }

private val LibrarySort.direction: StringResource
    get() = when (by) {
        LibrarySortKey.TITLE -> if (reversed) Res.string.sort_z_to_a else Res.string.sort_a_to_z

        LibrarySortKey.SCORE, LibrarySortKey.PROGRESS ->
            if (reversed) Res.string.sort_lowest_first else Res.string.sort_highest_first

        LibrarySortKey.LAST_UPDATED, LibrarySortKey.LAST_ADDED, LibrarySortKey.STARTED, LibrarySortKey.COMPLETED ->
            if (reversed) Res.string.sort_oldest_first else Res.string.sort_newest_first
    }
