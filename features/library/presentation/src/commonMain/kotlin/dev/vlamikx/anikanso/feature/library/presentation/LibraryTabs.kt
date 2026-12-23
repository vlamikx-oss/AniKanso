// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.semantics.clearAndSetSemantics
import dev.vlamikx.anikanso.core.designsystem.component.ControlHint
import dev.vlamikx.anikanso.core.designsystem.icon.AppIcons
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.ui.media.icon
import dev.vlamikx.anikanso.core.ui.media.label
import dev.vlamikx.anikanso.feature.library.domain.LibraryTab
import dev.vlamikx.anikanso.feature.library.domain.TabCount
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.Res
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.tab_hint
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.tab_with_count
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.type_anime
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.type_manga
import kotlinx.collections.immutable.ImmutableList
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** Switches between the anime and the manga of the Library. Neither is on while [selected] is null. */
@Composable
internal fun TypeSwitch(selected: MediaType?, onPick: (MediaType) -> Unit, modifier: Modifier = Modifier) {
    SingleChoiceSegmentedButtonRow(modifier) {
        MediaType.entries.forEachIndexed { index, type ->
            SegmentedButton(
                selected = type == selected,
                onClick = { onPick(type) },
                shape = SegmentedButtonDefaults.itemShape(index, MediaType.entries.size),
                modifier = Modifier.pointerHoverIcon(PointerIcon.Hand),
                // The button draws its icon at the top of a large font, so the check is part of the label.
                icon = {},
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(AniKansoTheme.spacing.small),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (type == selected) {
                        Icon(AppIcons.Done.painter(), null, Modifier.size(SegmentedButtonDefaults.IconSize))
                    }
                    Text(stringResource(type.word), maxLines = 1)
                }
            }
        }
    }
}

private val MediaType.word: StringResource
    get() = when (this) {
        MediaType.ANIME -> Res.string.type_anime
        MediaType.MANGA -> Res.string.type_manga
    }

/**
 * The status tabs and then the Custom lists, with how many titles each has. A status is its icon, and its word too while
 * it is open. A Custom list always has its name, because all of them share an icon.
 */
@OptIn(ExperimentalMaterial3Api::class) // The scrolling tab row.
@Composable
internal fun LibraryTabs(
    type: MediaType,
    tabs: ImmutableList<TabCount>,
    selected: LibraryTab,
    onPick: (LibraryTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    PrimaryScrollableTabRow(
        selectedTabIndex = tabs.indexOfFirst { it.tab == selected }.coerceAtLeast(0),
        modifier = modifier,
        edgePadding = AniKansoTheme.spacing.medium,
    ) {
        tabs.forEach { (tab, count) ->
            LibraryTabItem(tab, tab.name(type), count, selected = tab == selected, onClick = { onPick(tab) })
        }
    }
}

@Composable
private fun LibraryTabItem(tab: LibraryTab, name: String, count: Int, selected: Boolean, onClick: () -> Unit) {
    ControlHint(stringResource(Res.string.tab_hint, name, count)) { label ->
        Tab(
            selected = selected,
            onClick = onClick,
            modifier = label.pointerHoverIcon(PointerIcon.Hand),
            unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        ) {
            Row(
                modifier = Modifier
                    .padding(AniKansoTheme.spacing.medium)
                    .clearAndSetSemantics {},
                horizontalArrangement = Arrangement.spacedBy(AniKansoTheme.spacing.small),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(tab.icon.painter(filled = selected), contentDescription = null)
                val named = selected || tab is LibraryTab.CustomList
                Text(
                    text = if (named) stringResource(Res.string.tab_with_count, name, count) else count.toString(),
                    maxLines = 1,
                    style = MaterialTheme.typography.titleSmall,
                )
            }
        }
    }
}

internal val LibraryTab.icon: AppIcons
    get() = when (this) {
        is LibraryTab.Status -> status.icon
        is LibraryTab.CustomList -> AppIcons.CustomLists
    }

@Composable
private fun LibraryTab.name(type: MediaType): String = when (this) {
    is LibraryTab.Status -> stringResource(status.label(type))
    is LibraryTab.CustomList -> name
}
