// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.auth.presentation

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.scene.DialogSceneStrategy
import dev.vlamikx.anikanso.core.navigation.EntryInstaller
import dev.vlamikx.anikanso.core.navigation.Navigator
import dev.vlamikx.anikanso.feature.auth.api.LogOutKey
import dev.vlamikx.anikanso.feature.auth.api.LoginKey
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.Inject

/** Adds the login, on top of the screen it was opened from, and the question whether to log out, in a dialog over it. */
@ContributesIntoSet(AppScope::class)
@Inject
internal class LoginEntryInstaller : EntryInstaller {

    override fun EntryProviderScope<NavKey>.install(navigator: Navigator) {
        entry<LoginKey> { PlatformLoginRoute(onClose = navigator::back) }
        entry<LogOutKey>(metadata = DialogSceneStrategy.dialog()) {
            LogOutRoute(
                onClose = navigator::back,
                // The question is asked again, if it still matters, once they are logged in.
                onLogIn = { navigator.navigate(LoginKey, replaces = { it == LogOutKey }) },
            )
        }
    }
}
