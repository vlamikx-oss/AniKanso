// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.settings.presentation

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import dev.vlamikx.anikanso.core.designsystem.icon.AppIcons
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import kotlinx.collections.immutable.ImmutableList

/** One value the user can pick, and its name. */
internal data class Choice<T>(val value: T, val label: String)

/** A section of the page: its [title] above its rows. */
@Composable
internal fun SettingsSection(title: String, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Column(modifier) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .padding(horizontal = AniKansoTheme.spacing.medium, vertical = AniKansoTheme.spacing.small)
                .semantics { heading() },
        )
        content()
    }
}

/** The name of a Setting whose choices are listed below it. */
@Composable
internal fun SettingLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier
            .padding(horizontal = AniKansoTheme.spacing.medium, vertical = AniKansoTheme.spacing.small)
            .semantics { heading() },
    )
}

/** A Setting with few enough [choices] to show them all. */
@Composable
internal fun <T> InlineChoices(
    label: String,
    choices: ImmutableList<Choice<T>>,
    picked: T,
    onPick: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        SettingLabel(label)
        // One group, so a screen reader says which of them is picked.
        Column(Modifier.selectableGroup()) {
            choices.forEach { choice ->
                val selected = choice.value == picked
                // The whole row is the target, and the radio button only shows whether it is picked.
                ListItem(
                    leadingContent = { RadioButton(selected = selected, onClick = null) },
                    modifier = Modifier.fillMaxWidth().selectable(
                        selected = selected,
                        onClick = { onPick(choice.value) },
                        role = Role.RadioButton,
                    ),
                ) { Text(choice.label) }
            }
        }
    }
}

/** A Setting with more choices than fit the page: the row shows the picked one and opens a menu of them all. */
@Composable
internal fun <T> MenuChoices(
    label: String,
    choices: ImmutableList<Choice<T>>,
    picked: T,
    onPick: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        ListItem(
            supportingContent = { Text(choices.first { it.value == picked }.label) },
            trailingContent = { Icon(AppIcons.OpenDropdown.painter(), contentDescription = null) },
            modifier = Modifier.fillMaxWidth().clickable(role = Role.DropdownList) { open = true },
        ) { Text(label) }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            choices.forEach { choice ->
                val selected = choice.value == picked
                DropdownMenuItem(
                    text = { Text(choice.label) },
                    onClick = {
                        open = false
                        onPick(choice.value)
                    },
                    modifier = Modifier.semantics { this.selected = selected },
                    trailingIcon = if (selected) {
                        { Icon(AppIcons.Done.painter(), contentDescription = null) }
                    } else {
                        null
                    },
                )
            }
        }
    }
}

/** A Setting that is on or off, with a [line] that says what on does. The whole row switches it while [enabled]. */
@Composable
internal fun SwitchRow(
    label: String,
    line: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    ListItem(
        supportingContent = { Text(line) },
        trailingContent = { Switch(checked = checked, onCheckedChange = null, enabled = enabled) },
        modifier = modifier.fillMaxWidth().toggleable(
            value = checked,
            enabled = enabled,
            role = Role.Switch,
            onValueChange = onCheckedChange,
        ),
    ) {
        val color = MaterialTheme.colorScheme.onSurface
        Text(label, color = if (enabled) color else color.copy(alpha = DISABLED_ALPHA))
    }
}

/** How visible Material draws the text of something disabled. */
private const val DISABLED_ALPHA = 0.38f
