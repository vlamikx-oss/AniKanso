// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.media.presentation

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import dev.vlamikx.anikanso.core.navigation.EntryInstaller
import dev.vlamikx.anikanso.core.navigation.Navigator
import dev.vlamikx.anikanso.core.ui.AppMessages
import dev.vlamikx.anikanso.feature.auth.api.LoginKey
import dev.vlamikx.anikanso.feature.discover.api.GenreSearchKey
import dev.vlamikx.anikanso.feature.discover.api.SeasonalKey
import dev.vlamikx.anikanso.feature.discover.api.TagSearchKey
import dev.vlamikx.anikanso.feature.media.api.MediaKey
import dev.vlamikx.anikanso.feature.settings.api.SettingsKey
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.Inject

/** Adds Media details. It takes the whole window, however wide. */
@ContributesIntoSet(AppScope::class)
@Inject
internal class MediaEntryInstaller(private val messages: AppMessages) : EntryInstaller {

    override fun EntryProviderScope<NavKey>.install(navigator: Navigator) {
        entry<MediaKey> { key ->
            MediaRoute(
                messages = messages,
                mediaId = key.id,
                onBack = navigator::back,
                onLogIn = { navigator.navigate(LoginKey) },
                onOpenSettings = { navigator.navigate(SettingsKey) },
                onOpenGenre = { type, genre -> navigator.navigate(GenreSearchKey(type, genre)) },
                onOpenTag = { type, tag -> navigator.navigate(TagSearchKey(type, tag)) },
                onOpenSeason = { season -> navigator.navigate(SeasonalKey(season.season, season.year)) },
            )
        }
    }
}
