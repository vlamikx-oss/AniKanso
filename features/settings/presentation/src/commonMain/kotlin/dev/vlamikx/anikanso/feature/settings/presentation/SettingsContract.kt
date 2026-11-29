// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.settings.presentation

import androidx.compose.runtime.Immutable
import dev.vlamikx.anikanso.feature.settings.domain.ThemeSetting

/** What the settings screen shows. [theme] is null until the settings file has been read, which is quick. */
@Immutable
internal data class SettingsState(val theme: ThemeSetting? = null)

/** What the user can do on the settings screen. */
internal sealed interface SettingsEvent {

    /** The user picked [theme]. */
    data class ThemePicked(val theme: ThemeSetting) : SettingsEvent
}

// The settings screen tells its UI nothing once, so its ViewModel's side effects are `Nothing`.
