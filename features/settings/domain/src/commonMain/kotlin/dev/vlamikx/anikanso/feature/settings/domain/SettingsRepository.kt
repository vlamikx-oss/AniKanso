// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.settings.domain

import kotlinx.coroutines.flow.Flow

/** The settings the user picked, kept across restarts. */
interface SettingsRepository {

    /** The theme now, and again each time it changes. [ThemeSetting.System] until the user picks one. */
    fun theme(): Flow<ThemeSetting>

    /** Makes [theme] the theme. A failure is an `AppError`, and the theme stays what it was. */
    suspend fun setTheme(theme: ThemeSetting): Result<Unit>
}
