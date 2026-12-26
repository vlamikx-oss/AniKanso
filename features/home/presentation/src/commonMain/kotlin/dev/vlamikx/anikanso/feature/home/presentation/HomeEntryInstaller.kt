// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.home.presentation

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import dev.vlamikx.anikanso.core.navigation.EntryInstaller
import dev.vlamikx.anikanso.core.navigation.Navigator
import dev.vlamikx.anikanso.core.ui.AppMessages
import dev.vlamikx.anikanso.feature.auth.api.LoginKey
import dev.vlamikx.anikanso.feature.discover.api.DiscoverKey
import dev.vlamikx.anikanso.feature.home.api.HomeKey
import dev.vlamikx.anikanso.feature.library.api.EditEntryKey
import dev.vlamikx.anikanso.feature.media.api.MediaKey
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.Inject

/** Adds Home. It takes the whole window, however wide. */
@ContributesIntoSet(AppScope::class)
@Inject
internal class HomeEntryInstaller(private val messages: AppMessages) : EntryInstaller {

    override fun EntryProviderScope<NavKey>.install(navigator: Navigator) {
        entry<HomeKey> {
            HomeRoute(
                messages = messages,
                open = HomeLinks(
                    login = { navigator.navigate(LoginKey) },
                    discover = { navigator.switchTo(DiscoverKey) },
                    media = { mediaId -> navigator.navigate(MediaKey(mediaId)) },
                    editEntry = { mediaId -> navigator.navigate(EditEntryKey(mediaId)) },
                ),
            )
        }
    }
}
