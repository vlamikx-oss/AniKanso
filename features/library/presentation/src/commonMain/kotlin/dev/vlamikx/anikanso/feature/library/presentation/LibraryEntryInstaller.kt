// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.presentation

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import dev.vlamikx.anikanso.core.navigation.BottomSheet
import dev.vlamikx.anikanso.core.navigation.EntryInstaller
import dev.vlamikx.anikanso.core.navigation.Navigator
import dev.vlamikx.anikanso.core.ui.AppMessages
import dev.vlamikx.anikanso.feature.auth.api.LoginKey
import dev.vlamikx.anikanso.feature.discover.api.DiscoverKey
import dev.vlamikx.anikanso.feature.library.api.EditEntryKey
import dev.vlamikx.anikanso.feature.library.api.LibraryKey
import dev.vlamikx.anikanso.feature.media.api.MediaKey
import dev.vlamikx.anikanso.feature.settings.api.SettingsKey
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.Inject

/** Adds the Library, which takes the whole window, however wide, and the sheet that edits an entry over any screen. */
@ContributesIntoSet(AppScope::class)
@Inject
internal class LibraryEntryInstaller(private val messages: AppMessages) : EntryInstaller {

    override fun EntryProviderScope<NavKey>.install(navigator: Navigator) {
        entry<LibraryKey> {
            LibraryRoute(
                messages = messages,
                picks = navigator.picksOf(LibraryKey),
                open = LibraryLinks(
                    login = { navigator.navigate(LoginKey) },
                    media = { mediaId -> navigator.navigate(MediaKey(mediaId)) },
                    editEntry = { mediaId -> navigator.navigate(EditEntryKey(mediaId)) },
                    discover = { navigator.switchTo(DiscoverKey) },
                ),
            )
        }
        entry<EditEntryKey>(metadata = BottomSheet.metadata()) { key ->
            EditEntryRoute(
                mediaId = key.mediaId,
                onClose = { navigator.close(key) },
                onLogIn = { navigator.navigate(LoginKey) },
                onOpenSettings = { navigator.navigate(SettingsKey) },
            )
        }
    }
}
