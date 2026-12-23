// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.settings.domain

import kotlinx.coroutines.flow.Flow

/**
 * How the user wants the app to look, kept across restarts. The Settings that other Features read too are
 * `DeviceSettings`.
 *
 * Each flow gives the value now, and again each time it changes. A setter that fails does so with an `AppError`, and
 * the Setting stays what it was.
 */
interface SettingsRepository {

    /** [ThemeSetting.System] until the user picks a theme. */
    fun theme(): Flow<ThemeSetting>

    /** [ColorSetting.Wallpaper] until the user picks a colour. */
    fun color(): Flow<ColorSetting>

    /** Whether the dark theme's background is black. It isn't until the user turns it on. */
    fun pureBlack(): Flow<Boolean>

    suspend fun setTheme(theme: ThemeSetting): Result<Unit>

    suspend fun setColor(color: ColorSetting): Result<Unit>

    suspend fun setPureBlack(on: Boolean): Result<Unit>
}
