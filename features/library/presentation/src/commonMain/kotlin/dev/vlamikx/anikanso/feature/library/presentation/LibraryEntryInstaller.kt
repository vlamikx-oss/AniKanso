// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.presentation

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import dev.vlamikx.anikanso.core.navigation.EntryInstaller
import dev.vlamikx.anikanso.core.navigation.Navigator
import dev.vlamikx.anikanso.feature.auth.api.LoginKey
import dev.vlamikx.anikanso.feature.discover.api.DiscoverKey
import dev.vlamikx.anikanso.feature.library.api.LibraryKey
import dev.vlamikx.anikanso.feature.media.api.MediaKey
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.Inject

/** Adds the Library. It takes the whole window, however wide. */
@ContributesIntoSet(AppScope::class)
@Inject
internal class LibraryEntryInstaller : EntryInstaller {

    override fun EntryProviderScope<NavKey>.install(navigator: Navigator) {
        entry<LibraryKey> {
            LibraryRoute(
                picks = navigator.picksOf(LibraryKey),
                onLogIn = { navigator.navigate(LoginKey) },
                onOpenMedia = { mediaId -> navigator.navigate(MediaKey(mediaId)) },
                onBrowseDiscover = { navigator.switchTo(DiscoverKey) },
            )
        }
    }
}
