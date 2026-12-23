// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.designsystem.component

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import dev.vlamikx.anikanso.core.designsystem.icon.AppIcons
import dev.vlamikx.anikanso.core.designsystem.preview.AniKansoPreview
import dev.vlamikx.anikanso.core.designsystem.preview.FormFactorPreviews
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

/**
 * Chips of which one is always selected, with a check, such as what a search looks for. [label] names an option. They
 * scroll sideways where they don't fit, to the [selected] one at first, and [contentPadding] scrolls with them.
 */
@Composable
fun <T> ChoiceChips(
    options: ImmutableList<T>,
    selected: T,
    onSelect: (T) -> Unit,
    label: @Composable (T) -> String,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
) {
    Row(
        modifier = modifier.horizontalScroll(rememberScrollState()).padding(contentPadding).selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(AniKansoTheme.spacing.small),
    ) {
        options.forEach { option -> ChoiceChip(label(option), option == selected, onClick = { onSelect(option) }) }
    }
}

@Composable
private fun ChoiceChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val intoView = remember { BringIntoViewRequester() }
    LaunchedEffect(selected) {
        if (!selected) return@LaunchedEffect
        // A new chip has no place to scroll to before the first frame is laid out.
        withFrameNanos {}
        intoView.bringIntoView()
    }
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, maxLines = 1) },
        modifier = Modifier
            .bringIntoViewRequester(intoView)
            .pointerHoverIcon(PointerIcon.Hand)
            // Material makes it a checkbox, which could be unchecked.
            .semantics { role = Role.RadioButton },
        leadingIcon = if (selected) {
            { Icon(AppIcons.Done.painter(), contentDescription = null, Modifier.size(FilterChipDefaults.IconSize)) }
        } else {
            null
        },
    )
}

@FormFactorPreviews
@Composable
internal fun ChoiceChipsPreview() {
    AniKansoPreview {
        Surface {
            ChoiceChips(
                options = persistentListOf("Anime", "Manga", "Characters", "Staff", "Studios"),
                selected = "Anime",
                onSelect = {},
                label = { it },
                contentPadding = PaddingValues(AniKansoTheme.spacing.medium),
            )
        }
    }
}
