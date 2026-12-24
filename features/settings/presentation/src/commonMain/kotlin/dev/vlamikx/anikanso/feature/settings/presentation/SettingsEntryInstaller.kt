// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.settings.presentation

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import dev.vlamikx.anikanso.core.navigation.EntryInstaller
import dev.vlamikx.anikanso.core.navigation.Navigator
import dev.vlamikx.anikanso.feature.auth.api.LoginKey
import dev.vlamikx.anikanso.feature.settings.api.LicencesKey
import dev.vlamikx.anikanso.feature.settings.api.SettingsKey
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.Inject

/** Adds the settings screen and the licences list. Each takes the whole window, however wide. */
@ContributesIntoSet(AppScope::class)
@Inject
internal class SettingsEntryInstaller : EntryInstaller {

    override fun EntryProviderScope<NavKey>.install(navigator: Navigator) {
        entry<SettingsKey> {
            SettingsRoute(
                onBack = navigator::back,
                onLogIn = { navigator.navigate(LoginKey) },
                onOpenLicences = { navigator.navigate(LicencesKey) },
            )
        }
        entry<LicencesKey> { LicencesRoute(onBack = navigator::back) }
    }
}
