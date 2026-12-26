// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.settings.presentation

import androidx.compose.runtime.Immutable
import dev.vlamikx.anikanso.core.designsystem.component.StoredImage
import dev.vlamikx.anikanso.core.model.ListLayout
import dev.vlamikx.anikanso.core.model.ViewerOptionValues
import dev.vlamikx.anikanso.core.model.VoiceActorLanguage
import dev.vlamikx.anikanso.core.ui.LoadFailure
import dev.vlamikx.anikanso.feature.auth.api.ViewerOption
import dev.vlamikx.anikanso.feature.settings.domain.ColorSetting
import dev.vlamikx.anikanso.feature.settings.domain.ThemeSetting

/** What the settings page shows. */
@Immutable
internal data class SettingsState(
    /** Whether nobody is logged in: the login card is in the place of their viewer then. */
    val guest: Boolean,
    /** The version of the app, as About shows and copies it. */
    val version: String,
    /** Null for a Guest, and until the Viewer has been read from the database, which is quick. */
    val viewer: ViewerState? = null,
    /** Null until the settings file has been read, which is quick. */
    val choices: SettingsChoices? = null,
)

/** Who is logged in, and their Viewer options. */
@Immutable
internal data class ViewerState(
    val name: String,
    /** Null when AniList has none. */
    val avatar: StoredImage?,
    /** Whether the login is in a plain file, because this computer has no keyring. */
    val keptWithoutKeyring: Boolean,
    /** What AniList has, or will have once the changes on their way are saved. */
    val options: ViewerOptionValues,
    /** Why the options can't be changed now, or null when they can. */
    val lock: OptionsLock? = null,
)

/** Why the Viewer options can't be changed. */
internal enum class OptionsLock { Offline, LoggedOut }

/** What the user picked for each Setting on the page, or its default. */
@Immutable
internal data class SettingsChoices(
    val theme: ThemeSetting,
    /** As it is kept: the page shows the wallpaper as vermilion where the app can't have the wallpaper's colours. */
    val color: ColorSetting,
    val pureBlack: Boolean,
    val listLayout: ListLayout,
    val voiceActorLanguage: VoiceActorLanguage,
    val blurAdultCovers: Boolean,
)

/** What the user can do on the settings page. */
internal sealed interface SettingsEvent {

    /** A pick of one of the Settings, which this device keeps. */
    sealed interface SettingPicked : SettingsEvent

    /** A pick of one of the Viewer options, or a second try after it failed. */
    data class OptionPicked(val option: ViewerOption) : SettingsEvent

    data class BlurAdultCoversSwitched(val on: Boolean) : SettingPicked

    data object MoreOnAniListClicked : SettingsEvent

    data object LogOutClicked : SettingsEvent

    data class ThemePicked(val theme: ThemeSetting) : SettingPicked

    data class ColorPicked(val color: ColorSetting) : SettingPicked

    data class PureBlackSwitched(val on: Boolean) : SettingPicked

    data class ListLayoutPicked(val layout: ListLayout) : SettingPicked

    data class VoiceActorLanguagePicked(val language: VoiceActorLanguage) : SettingPicked

    data object VersionClicked : SettingsEvent

    data class AboutLinkClicked(val link: AboutLink) : SettingsEvent

    data object LicencesClicked : SettingsEvent

    data object LogInClicked : SettingsEvent

    data object BackClicked : SettingsEvent
}

/** The pages that About opens. */
internal enum class AboutLink { SourceCode, PrivacyPolicy, ReportProblem }

internal sealed interface SettingsSideEffect {

    data object GoBack : SettingsSideEffect

    data object OpenLogin : SettingsSideEffect

    data object OpenLicences : SettingsSideEffect

    /** Asks whether to log out. */
    data object OpenLogOut : SettingsSideEffect

    /** Opens a page in the browser. */
    data class OpenPage(val url: String) : SettingsSideEffect

    /** Puts [version] on the clipboard, and says so where the system doesn't. */
    data class CopyVersion(val version: String) : SettingsSideEffect

    /** AniList didn't get [option], which shows as it was again. The user may try once more. */
    data class ChangeFailed(val option: ViewerOption, val failure: LoadFailure) : SettingsSideEffect

    /** The same, because AniList no longer accepts the login. */
    data object ChangeNeedsLogin : SettingsSideEffect
}
