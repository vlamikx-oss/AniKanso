// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.settings.presentation

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import dev.vlamikx.anikanso.core.designsystem.preview.AniKansoPreview
import dev.vlamikx.anikanso.core.designsystem.preview.FormFactorPreviews
import dev.vlamikx.anikanso.core.designsystem.theme.AniKansoTheme
import dev.vlamikx.anikanso.core.designsystem.theme.ColorSource
import dev.vlamikx.anikanso.core.model.ListLayout
import dev.vlamikx.anikanso.core.model.VoiceActorLanguage
import dev.vlamikx.anikanso.feature.settings.domain.ColorSetting
import dev.vlamikx.anikanso.feature.settings.domain.ThemeSetting

/** A Guest's page, with every Setting at its default on Android. */
@FormFactorPreviews
@Composable
internal fun SettingsScreenPreview() {
    AniKansoPreview { PreviewScreen(SettingsState(guest = true, choices = DefaultChoices)) }
}

/** The page of someone who is logged in, on the desktop: there is no Wallpaper swatch, and vermilion is picked. */
@FormFactorPreviews
@Composable
internal fun SettingsScreenLoggedInPreview() {
    AniKansoPreview {
        SettingsScreen(SettingsState(guest = false, choices = DefaultChoices), onEvent = {}, wallpaper = null)
    }
}

/** Pure black, which the light previews ignore. */
@FormFactorPreviews
@Composable
internal fun SettingsScreenPureBlackPreview() {
    AniKansoTheme(colorSource = ColorSource.Teal, pureBlack = true) {
        PreviewScreen(
            SettingsState(guest = true, choices = DefaultChoices.copy(color = ColorSetting.Teal, pureBlack = true)),
        )
    }
}

/** The wallpaper's colour is one of the theme's here, so every capture looks the same on every machine. */
@Composable
private fun PreviewScreen(state: SettingsState) {
    SettingsScreen(state, onEvent = {}, wallpaper = MaterialTheme.colorScheme.tertiary)
}

/** Every Setting at its default, on Android. The tests start from it too. */
internal val DefaultChoices = SettingsChoices(
    theme = ThemeSetting.System,
    color = ColorSetting.Wallpaper,
    pureBlack = false,
    listLayout = ListLayout.Standard,
    voiceActorLanguage = VoiceActorLanguage.JAPANESE,
)
