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
import androidx.compose.material3.LocalContentColor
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import dev.vlamikx.anikanso.core.designsystem.icon.AppIcons
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import kotlinx.collections.immutable.ImmutableList

/** One value the user can pick, and its name. */
internal data class Choice<T>(val value: T, val label: String)

/** A section of the page: its [title] above its rows. */
@Composable
internal fun SettingsSection(title: String, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Column(modifier) {
        Heading(title, MaterialTheme.typography.titleSmall, MaterialTheme.colorScheme.primary)
        content()
    }
}

/** The name of a Setting or a Viewer option whose choices are listed below it. */
@Composable
internal fun SettingLabel(text: String, modifier: Modifier = Modifier) {
    Heading(text, MaterialTheme.typography.labelLarge, MaterialTheme.colorScheme.onSurfaceVariant, modifier)
}

@Composable
private fun Heading(text: String, style: TextStyle, color: Color, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = style,
        color = color,
        modifier = modifier
            .padding(horizontal = AniKansoTheme.spacing.medium, vertical = AniKansoTheme.spacing.small)
            .semantics { heading() },
    )
}

/** A Setting or a Viewer option with few enough [choices] to show them all. */
@Composable
internal fun <T> InlineChoices(
    label: String,
    choices: ImmutableList<Choice<T>>,
    picked: T,
    onPick: (T) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Column(modifier) {
        SettingLabel(label)
        // One group, so a screen reader says which of them is picked.
        Column(Modifier.selectableGroup()) {
            choices.forEach { choice ->
                val selected = choice.value == picked
                // The whole row is the target, and the radio button only shows whether it is picked.
                ListItem(
                    leadingContent = { RadioButton(selected = selected, onClick = null, enabled = enabled) },
                    modifier = Modifier.fillMaxWidth().selectable(
                        selected = selected,
                        enabled = enabled,
                        onClick = { onPick(choice.value) },
                        role = Role.RadioButton,
                    ),
                ) { RowText(choice.label, enabled) }
            }
        }
    }
}

/**
 * A Setting or a Viewer option with more choices than fit the page: the row shows the picked one and opens a menu of them all. [line] says
 * what a pick does, where its name alone could mislead.
 */
@Composable
internal fun <T> MenuChoices(
    label: String,
    choices: ImmutableList<Choice<T>>,
    picked: T,
    onPick: (T) -> Unit,
    modifier: Modifier = Modifier,
    line: String? = null,
    enabled: Boolean = true,
) {
    var open by remember { mutableStateOf(false) }
    Box(modifier) {
        ListItem(
            supportingContent = {
                Column {
                    RowText(choices.first { it.value == picked }.label, enabled)
                    if (line != null) RowText(line, enabled)
                }
            },
            trailingContent = {
                val color = LocalContentColor.current
                Icon(
                    painter = AppIcons.OpenDropdown.painter(),
                    contentDescription = null,
                    tint = if (enabled) color else color.copy(alpha = DISABLED_ALPHA),
                )
            },
            modifier = Modifier.fillMaxWidth().clickable(enabled = enabled, role = Role.DropdownList) { open = true },
        ) { RowText(label, enabled) }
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

/** A Setting or a Viewer option that is on or off. A [line] says what on does where the name doesn't. The whole row switches it while [enabled]. */
@Composable
internal fun SwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    line: String? = null,
    enabled: Boolean = true,
) {
    ListItem(
        supportingContent = line?.let { { Text(it) } },
        trailingContent = { Switch(checked = checked, onCheckedChange = null, enabled = enabled) },
        modifier = modifier.fillMaxWidth().toggleable(
            value = checked,
            enabled = enabled,
            role = Role.Switch,
            onValueChange = onCheckedChange,
        ),
    ) { RowText(label, enabled) }
}

/** A row that opens a page outside the app. */
@Composable
internal fun LinkRow(label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    ListItem(
        trailingContent = { Icon(AppIcons.OpenInBrowser.painter(), contentDescription = null) },
        modifier = modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick),
    ) { Text(label) }
}

/** A row that opens another page of the app. [line] says more about it. */
@Composable
internal fun PageRow(label: String, line: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    ListItem(
        supportingContent = { Text(line) },
        trailingContent = { Icon(AppIcons.Next.painter(), contentDescription = null) },
        modifier = modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick),
    ) { Text(label) }
}

/** A fact that a tap copies. [copyLabel] tells a screen reader so. */
@Composable
internal fun CopyRow(
    label: String,
    value: String,
    copyLabel: String,
    onCopy: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ListItem(
        supportingContent = { Text(value) },
        trailingContent = { Icon(AppIcons.Copy.painter(), contentDescription = null) },
        modifier = modifier.fillMaxWidth().clickable(onClickLabel = copyLabel, role = Role.Button, onClick = onCopy),
    ) { Text(label) }
}

/** A line that only says something. */
@Composable
internal fun QuietLine(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        modifier = modifier,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodyMedium,
    )
}

/** Text in the colour its place in the row gives, fainter while the row is disabled. */
@Composable
private fun RowText(text: String, enabled: Boolean) {
    val color = LocalContentColor.current
    Text(text, color = if (enabled) color else color.copy(alpha = DISABLED_ALPHA))
}

/** How visible Material draws the text of something disabled. */
private const val DISABLED_ALPHA = 0.38f
