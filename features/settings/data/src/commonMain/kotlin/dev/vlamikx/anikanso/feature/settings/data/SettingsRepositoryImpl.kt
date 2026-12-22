// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.settings.data

import dev.vlamikx.anikanso.core.datastore.Setting
import dev.vlamikx.anikanso.core.datastore.SettingsStore
import dev.vlamikx.anikanso.feature.settings.domain.SettingsRepository
import dev.vlamikx.anikanso.feature.settings.domain.ThemeSetting
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.flow.Flow

/** Keeps the settings in the app's settings file, through [store]. */
@ContributesBinding(AppScope::class)
@Inject
internal class SettingsRepositoryImpl(private val store: SettingsStore) : SettingsRepository {

    override fun theme(): Flow<ThemeSetting> = store.value(Theme)

    override suspend fun setTheme(theme: ThemeSetting): Result<Unit> = store.set(Theme, theme)
}

/** The theme. A name this version doesn't know, written by a newer one, follows the system. */
private val Theme = Setting(
    name = "theme",
    default = ThemeSetting.System,
    storedValues = mapOf(
        ThemeSetting.System to "system",
        ThemeSetting.Light to "light",
        ThemeSetting.Dark to "dark",
    ),
)
