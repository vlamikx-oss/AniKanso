// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.settings.presentation

import androidx.compose.runtime.Immutable
import dev.vlamikx.anikanso.core.model.ListLayout
import dev.vlamikx.anikanso.core.model.VoiceActorLanguage
import dev.vlamikx.anikanso.feature.settings.domain.ColorSetting
import dev.vlamikx.anikanso.feature.settings.domain.ThemeSetting

/** What the settings page shows. */
@Immutable
internal data class SettingsState(
    /** Whether nobody is logged in: the login card is in the place of their account then. */
    val guest: Boolean,
    /** Null until the settings file has been read, which is quick. */
    val choices: SettingsChoices? = null,
)

/** What the user picked for each Setting on the page, or its default. */
@Immutable
internal data class SettingsChoices(
    val theme: ThemeSetting,
    /** As it is kept: the page shows the wallpaper as vermilion where the app can't have the wallpaper's colours. */
    val color: ColorSetting,
    val pureBlack: Boolean,
    val listLayout: ListLayout,
    val voiceActorLanguage: VoiceActorLanguage,
)

/** What the user can do on the settings page. */
internal sealed interface SettingsEvent {

    data class ThemePicked(val theme: ThemeSetting) : SettingsEvent

    data class ColorPicked(val color: ColorSetting) : SettingsEvent

    data class PureBlackSwitched(val on: Boolean) : SettingsEvent

    data class ListLayoutPicked(val layout: ListLayout) : SettingsEvent

    data class VoiceActorLanguagePicked(val language: VoiceActorLanguage) : SettingsEvent

    data object LogInClicked : SettingsEvent

    data object BackClicked : SettingsEvent
}

internal sealed interface SettingsSideEffect {

    data object GoBack : SettingsSideEffect

    data object OpenLogin : SettingsSideEffect
}
