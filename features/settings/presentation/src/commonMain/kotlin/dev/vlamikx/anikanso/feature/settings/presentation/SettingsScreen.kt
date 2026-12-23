// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.settings.presentation

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import dev.vlamikx.anikanso.core.designsystem.component.ScreenScaffold
import dev.vlamikx.anikanso.core.designsystem.preview.AniKansoPreview
import dev.vlamikx.anikanso.core.designsystem.preview.FormFactorPreviews
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.ui.BackButton
import dev.vlamikx.anikanso.feature.settings.domain.ThemeSetting
import dev.vlamikx.anikanso.feature.settings.presentation.generated.resources.Res
import dev.vlamikx.anikanso.feature.settings.presentation.generated.resources.settings_theme
import dev.vlamikx.anikanso.feature.settings.presentation.generated.resources.settings_title
import dev.vlamikx.anikanso.feature.settings.presentation.generated.resources.theme_dark
import dev.vlamikx.anikanso.feature.settings.presentation.generated.resources.theme_light
import dev.vlamikx.anikanso.feature.settings.presentation.generated.resources.theme_system
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** The settings: for now, the theme, picked from light, dark and the system's. */
// `TopAppBar` is experimental in Material 3. Every opt-in is allowed where an API needs it (ADR-0014).
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SettingsScreen(state: SettingsState, onEvent: (SettingsEvent) -> Unit, modifier: Modifier = Modifier) {
    ScreenScaffold(
        modifier = modifier.testTag(TestTags.SCREEN),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(Res.string.settings_title)) },
                navigationIcon = { BackButton(onClick = { onEvent(SettingsEvent.BackClicked) }) },
            )
        },
    ) { contentPadding ->
        Column(modifier = Modifier.padding(contentPadding).verticalScroll(rememberScrollState())) {
            Text(
                text = stringResource(Res.string.settings_theme),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .padding(horizontal = AniKansoTheme.spacing.medium, vertical = AniKansoTheme.spacing.small)
                    .semantics { heading() },
            )
            // One group, so a screen reader says which of the three is picked.
            Column(modifier = Modifier.selectableGroup()) {
                ThemeSetting.entries.forEach { theme ->
                    ThemeOption(
                        label = theme.label,
                        selected = theme == state.theme,
                        onClick = { onEvent(SettingsEvent.ThemePicked(theme)) },
                    )
                }
            }
        }
    }
}

/** One theme to pick: the whole row is the target, and the radio button only shows whether it is picked. */
@Composable
private fun ThemeOption(label: StringResource, selected: Boolean, onClick: () -> Unit) {
    ListItem(
        leadingContent = { RadioButton(selected = selected, onClick = null) },
        modifier = Modifier.fillMaxWidth().selectable(selected = selected, onClick = onClick, role = Role.RadioButton),
    ) { Text(stringResource(label)) }
}

@FormFactorPreviews
@Composable
internal fun SettingsScreenPreview() {
    AniKansoPreview {
        SettingsScreen(state = SettingsState(theme = ThemeSetting.System), onEvent = {})
    }
}

private val ThemeSetting.label: StringResource
    get() = when (this) {
        ThemeSetting.System -> Res.string.theme_system
        ThemeSetting.Light -> Res.string.theme_light
        ThemeSetting.Dark -> Res.string.theme_dark
    }
