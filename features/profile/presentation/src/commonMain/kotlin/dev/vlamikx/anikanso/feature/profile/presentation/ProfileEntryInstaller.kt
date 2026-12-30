// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.profile.presentation

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import dev.vlamikx.anikanso.core.navigation.EntryInstaller
import dev.vlamikx.anikanso.core.navigation.Navigator
import dev.vlamikx.anikanso.core.ui.AppMessages
import dev.vlamikx.anikanso.feature.auth.api.LoginKey
import dev.vlamikx.anikanso.feature.profile.api.FavouritesKey
import dev.vlamikx.anikanso.feature.profile.api.ProfileKey
import dev.vlamikx.anikanso.feature.profile.api.StatsKey
import dev.vlamikx.anikanso.feature.settings.api.SettingsKey
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.Inject

/** Adds Profile, the Stats and the Favourites it opens. Each takes the whole window, however wide. */
@ContributesIntoSet(AppScope::class)
@Inject
internal class ProfileEntryInstaller(private val messages: AppMessages) : EntryInstaller {

    override fun EntryProviderScope<NavKey>.install(navigator: Navigator) {
        entry<ProfileKey> {
            ProfileRoute(
                messages = messages,
                onOpenSettings = { navigator.navigate(SettingsKey) },
                onLogIn = { navigator.navigate(LoginKey) },
                onOpenFavourites = { navigator.navigate(FavouritesKey) },
                onOpenStats = { type -> navigator.navigate(StatsKey(type)) },
            )
        }
        entry<StatsKey> { key ->
            StatsRoute(
                messages = messages,
                type = key.type,
                onBack = navigator::back,
                onLogIn = { navigator.navigate(LoginKey) },
                onOpen = navigator::navigate,
            )
        }
        entry<FavouritesKey> {
            FavouritesRoute(messages, onBack = navigator::back, onOpen = navigator::navigate)
        }
    }
}
