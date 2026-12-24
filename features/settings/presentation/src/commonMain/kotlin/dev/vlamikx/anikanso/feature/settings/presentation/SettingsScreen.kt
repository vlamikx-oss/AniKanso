// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.settings.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import dev.vlamikx.anikanso.core.designsystem.component.CenteredPane
import dev.vlamikx.anikanso.core.designsystem.component.LoginCard
import dev.vlamikx.anikanso.core.designsystem.component.ScreenScaffold
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.designsystem.theme.ColorSource
import dev.vlamikx.anikanso.core.designsystem.theme.swatchColor
import dev.vlamikx.anikanso.core.model.ListLayout
import dev.vlamikx.anikanso.core.model.VoiceActorLanguage
import dev.vlamikx.anikanso.core.ui.BackButton
import dev.vlamikx.anikanso.feature.settings.domain.ThemeSetting
import dev.vlamikx.anikanso.feature.settings.presentation.generated.resources.Res
import dev.vlamikx.anikanso.feature.settings.presentation.generated.resources.guest_line
import dev.vlamikx.anikanso.feature.settings.presentation.generated.resources.guest_title
import dev.vlamikx.anikanso.feature.settings.presentation.generated.resources.language_english
import dev.vlamikx.anikanso.feature.settings.presentation.generated.resources.language_french
import dev.vlamikx.anikanso.feature.settings.presentation.generated.resources.language_german
import dev.vlamikx.anikanso.feature.settings.presentation.generated.resources.language_hebrew
import dev.vlamikx.anikanso.feature.settings.presentation.generated.resources.language_hungarian
import dev.vlamikx.anikanso.feature.settings.presentation.generated.resources.language_italian
import dev.vlamikx.anikanso.feature.settings.presentation.generated.resources.language_japanese
import dev.vlamikx.anikanso.feature.settings.presentation.generated.resources.language_korean
import dev.vlamikx.anikanso.feature.settings.presentation.generated.resources.language_portuguese
import dev.vlamikx.anikanso.feature.settings.presentation.generated.resources.language_spanish
import dev.vlamikx.anikanso.feature.settings.presentation.generated.resources.list_layout_compact
import dev.vlamikx.anikanso.feature.settings.presentation.generated.resources.list_layout_standard
import dev.vlamikx.anikanso.feature.settings.presentation.generated.resources.settings_appearance
import dev.vlamikx.anikanso.feature.settings.presentation.generated.resources.settings_color
import dev.vlamikx.anikanso.feature.settings.presentation.generated.resources.settings_general
import dev.vlamikx.anikanso.feature.settings.presentation.generated.resources.settings_list_layout
import dev.vlamikx.anikanso.feature.settings.presentation.generated.resources.settings_pure_black
import dev.vlamikx.anikanso.feature.settings.presentation.generated.resources.settings_pure_black_line
import dev.vlamikx.anikanso.feature.settings.presentation.generated.resources.settings_theme
import dev.vlamikx.anikanso.feature.settings.presentation.generated.resources.settings_title
import dev.vlamikx.anikanso.feature.settings.presentation.generated.resources.settings_voice_actor_language
import dev.vlamikx.anikanso.feature.settings.presentation.generated.resources.theme_dark
import dev.vlamikx.anikanso.feature.settings.presentation.generated.resources.theme_light
import dev.vlamikx.anikanso.feature.settings.presentation.generated.resources.theme_system
import kotlinx.collections.immutable.toImmutableList
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * The settings: one column of sections. [wallpaper] is the wallpaper's colour, or null where the app can't have it, such
 * as on the desktop.
 */
// `TopAppBar` is experimental in Material 3. Every opt-in is allowed where an API needs it (ADR-0014).
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SettingsScreen(
    state: SettingsState,
    onEvent: (SettingsEvent) -> Unit,
    modifier: Modifier = Modifier,
    wallpaper: Color? = ColorSource.Wallpaper.swatchColor(),
    snackbarHost: @Composable () -> Unit = {},
) {
    ScreenScaffold(
        modifier = modifier.testTag(TestTags.SCREEN),
        snackbarHost = snackbarHost,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(Res.string.settings_title)) },
                navigationIcon = { BackButton(onClick = { onEvent(SettingsEvent.BackClicked) }) },
            )
        },
    ) { contentPadding ->
        CenteredPane(
            modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(contentPadding),
            maxWidth = SettingsMaxWidth,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(AniKansoTheme.spacing.medium)) {
                if (state.guest) {
                    LoginCard(
                        title = stringResource(Res.string.guest_title),
                        line = stringResource(Res.string.guest_line),
                        onLogIn = { onEvent(SettingsEvent.LogInClicked) },
                        modifier = Modifier.padding(horizontal = AniKansoTheme.spacing.medium),
                    )
                }
                if (state.choices != null) {
                    state.viewer?.let { AccountSection(it, state.choices.blurAdultCovers, onEvent) }
                    AppearanceSection(state.choices, wallpaper, onEvent)
                    GeneralSection(state.choices, onEvent)
                    AboutSection(state.version, onEvent)
                }
            }
        }
    }
}

@Composable
private fun AppearanceSection(choices: SettingsChoices, wallpaper: Color?, onEvent: (SettingsEvent) -> Unit) {
    SettingsSection(stringResource(Res.string.settings_appearance)) {
        InlineChoices(
            label = stringResource(Res.string.settings_theme),
            choices = ThemeSetting.entries.map { Choice(it, stringResource(it.label)) }.toImmutableList(),
            picked = choices.theme,
            onPick = { onEvent(SettingsEvent.ThemePicked(it)) },
        )
        SettingLabel(stringResource(Res.string.settings_color))
        ColorSwatches(
            picked = choices.color,
            wallpaper = wallpaper,
            onPick = { onEvent(SettingsEvent.ColorPicked(it)) },
        )
        SwitchRow(
            label = stringResource(Res.string.settings_pure_black),
            line = stringResource(Res.string.settings_pure_black_line),
            checked = choices.pureBlack,
            onCheckedChange = { onEvent(SettingsEvent.PureBlackSwitched(it)) },
            enabled = choices.theme != ThemeSetting.Light,
        )
        InlineChoices(
            label = stringResource(Res.string.settings_list_layout),
            choices = ListLayout.entries.map { Choice(it, stringResource(it.label)) }.toImmutableList(),
            picked = choices.listLayout,
            onPick = { onEvent(SettingsEvent.ListLayoutPicked(it)) },
        )
    }
}

@Composable
private fun GeneralSection(choices: SettingsChoices, onEvent: (SettingsEvent) -> Unit) {
    SettingsSection(stringResource(Res.string.settings_general)) {
        MenuChoices(
            label = stringResource(Res.string.settings_voice_actor_language),
            choices = VoiceActorLanguage.entries.map { Choice(it, stringResource(it.label)) }.toImmutableList(),
            picked = choices.voiceActorLanguage,
            onPick = { onEvent(SettingsEvent.VoiceActorLanguagePicked(it)) },
        )
    }
}

/** The page is narrower than the app's other single columns: a wide row would part a switch from its name. */
internal val SettingsMaxWidth = 680.dp

private val ThemeSetting.label: StringResource
    get() = when (this) {
        ThemeSetting.System -> Res.string.theme_system
        ThemeSetting.Light -> Res.string.theme_light
        ThemeSetting.Dark -> Res.string.theme_dark
    }

private val ListLayout.label: StringResource
    get() = when (this) {
        ListLayout.Standard -> Res.string.list_layout_standard
        ListLayout.Compact -> Res.string.list_layout_compact
    }

private val VoiceActorLanguage.label: StringResource
    get() = when (this) {
        VoiceActorLanguage.JAPANESE -> Res.string.language_japanese
        VoiceActorLanguage.ENGLISH -> Res.string.language_english
        VoiceActorLanguage.KOREAN -> Res.string.language_korean
        VoiceActorLanguage.ITALIAN -> Res.string.language_italian
        VoiceActorLanguage.SPANISH -> Res.string.language_spanish
        VoiceActorLanguage.PORTUGUESE -> Res.string.language_portuguese
        VoiceActorLanguage.FRENCH -> Res.string.language_french
        VoiceActorLanguage.GERMAN -> Res.string.language_german
        VoiceActorLanguage.HEBREW -> Res.string.language_hebrew
        VoiceActorLanguage.HUNGARIAN -> Res.string.language_hungarian
    }
