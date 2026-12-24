// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.settings.presentation

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import dev.vlamikx.anikanso.core.designsystem.component.CenteredPane
import dev.vlamikx.anikanso.core.designsystem.preview.AniKansoPreview
import dev.vlamikx.anikanso.core.designsystem.preview.FormFactorPreviews
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.designsystem.theme.ColorSource
import dev.vlamikx.anikanso.core.model.ListLayout
import dev.vlamikx.anikanso.core.model.ScoreFormat
import dev.vlamikx.anikanso.core.model.StaffNameLanguage
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.core.model.ViewerOptionValues
import dev.vlamikx.anikanso.core.model.VoiceActorLanguage
import dev.vlamikx.anikanso.feature.settings.domain.ColorSetting
import dev.vlamikx.anikanso.feature.settings.domain.ThemeSetting

/** A Guest's page, with every Setting at its default on Android. */
@FormFactorPreviews
@Composable
internal fun SettingsScreenPreview() {
    AniKansoPreview { PreviewScreen(SettingsState(guest = true, version = PREVIEW_VERSION, choices = DefaultChoices)) }
}

/**
 * The page of someone who is logged in, on a desktop without a keyring: there is no Wallpaper swatch, and vermilion is
 * picked.
 */
@FormFactorPreviews
@Composable
internal fun SettingsScreenLoggedInPreview() {
    AniKansoPreview {
        PreviewAccount(DefaultViewer.copy(keptWithoutKeyring = true))
    }
}

/** Offline, with adult content off, which leaves nothing to blur. */
@FormFactorPreviews
@Composable
internal fun SettingsScreenOfflinePreview() {
    AniKansoPreview {
        PreviewAccount(
            DefaultViewer.copy(
                options = DefaultViewer.options.copy(displayAdultContent = false),
                lock = OptionsLock.Offline,
            ),
        )
    }
}

/** AniList no longer accepts the login. */
@FormFactorPreviews
@Composable
internal fun SettingsScreenLapsedPreview() {
    AniKansoPreview { PreviewAccount(DefaultViewer.copy(lock = OptionsLock.LoggedOut)) }
}

@Composable
private fun PreviewAccount(viewer: ViewerState) {
    SettingsScreen(
        SettingsState(guest = false, version = PREVIEW_VERSION, viewer = viewer, choices = DefaultChoices),
        onEvent = {},
        wallpaper = null,
    )
}

/** Pure black, which the light previews ignore. */
@FormFactorPreviews
@Composable
internal fun SettingsScreenPureBlackPreview() {
    AniKansoTheme(colorSource = ColorSource.Teal, pureBlack = true) {
        PreviewScreen(
            SettingsState(
                guest = true,
                version = PREVIEW_VERSION,
                choices = DefaultChoices.copy(color = ColorSetting.Teal, pureBlack = true),
            ),
        )
    }
}

/** The end of the page alone, since most windows show it only once scrolled. */
@FormFactorPreviews
@Composable
internal fun AboutSectionPreview() {
    AniKansoPreview {
        Surface(Modifier.fillMaxSize()) {
            CenteredPane(maxWidth = SettingsMaxWidth) { AboutSection(PREVIEW_VERSION, onEvent = {}) }
        }
    }
}

/** The wallpaper's colour is one of the theme's here, so every capture looks the same on every machine. */
@Composable
private fun PreviewScreen(state: SettingsState) {
    SettingsScreen(state, onEvent = {}, wallpaper = MaterialTheme.colorScheme.tertiary)
}

internal const val PREVIEW_VERSION = "1.2.0 (1002000)"

/** Every Setting at its default, on Android. The tests start from it too. */
internal val DefaultChoices = SettingsChoices(
    theme = ThemeSetting.System,
    color = ColorSetting.Wallpaper,
    pureBlack = false,
    listLayout = ListLayout.Standard,
    voiceActorLanguage = VoiceActorLanguage.JAPANESE,
    blurAdultCovers = true,
)

/** Someone without an avatar, with adult content on and each other option at neither end of its choices. */
internal val DefaultViewer = ViewerState(
    name = "Kansou",
    avatar = null,
    keptWithoutKeyring = false,
    options = ViewerOptionValues(
        titleLanguage = TitleLanguage.ENGLISH,
        staffNameLanguage = StaffNameLanguage.ROMAJI,
        scoreFormat = ScoreFormat.POINT_10_DECIMAL,
        displayAdultContent = true,
    ),
)
