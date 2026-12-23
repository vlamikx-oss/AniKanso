// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.settings.data

import dev.vlamikx.anikanso.core.datastore.Setting
import dev.vlamikx.anikanso.core.datastore.SettingsStore
import dev.vlamikx.anikanso.feature.settings.domain.ColorSetting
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

    override fun color(): Flow<ColorSetting> = store.value(Color)

    override fun pureBlack(): Flow<Boolean> = store.value(PureBlack)

    override suspend fun setTheme(theme: ThemeSetting): Result<Unit> = store.set(Theme, theme)

    override suspend fun setColor(color: ColorSetting): Result<Unit> = store.set(Color, color)

    override suspend fun setPureBlack(on: Boolean): Result<Unit> = store.set(PureBlack, on)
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

private val Color = Setting(
    name = "color",
    default = ColorSetting.Wallpaper,
    storedValues = mapOf(
        ColorSetting.Wallpaper to "wallpaper",
        ColorSetting.Vermilion to "vermilion",
        ColorSetting.Red to "red",
        ColorSetting.Orange to "orange",
        ColorSetting.Yellow to "yellow",
        ColorSetting.Green to "green",
        ColorSetting.Teal to "teal",
        ColorSetting.Blue to "blue",
        ColorSetting.Purple to "purple",
        ColorSetting.Pink to "pink",
    ),
)

private val PureBlack = switch("pure_black", default = false)
