// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.settings.presentation

import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.model.ListLayout
import dev.vlamikx.anikanso.core.model.VoiceActorLanguage
import dev.vlamikx.anikanso.feature.settings.domain.ColorSetting
import dev.vlamikx.anikanso.feature.settings.domain.SettingsRepository
import dev.vlamikx.anikanso.feature.settings.domain.ThemeSetting
import kotlinx.coroutines.flow.MutableStateFlow

/** Every Setting at its default. */
internal val defaultChoices = SettingsChoices(
    theme = ThemeSetting.System,
    color = ColorSetting.Wallpaper,
    pureBlack = false,
    listLayout = ListLayout.Standard,
    voiceActorLanguage = VoiceActorLanguage.JAPANESE,
)

/** Keeps how the app looks in memory. While [failure] is set, every setter fails with it and changes nothing. */
internal class FakeSettingsRepository(var failure: AppError? = null) : SettingsRepository {

    val theme = MutableStateFlow(ThemeSetting.System)
    val color = MutableStateFlow(ColorSetting.Wallpaper)
    val pureBlack = MutableStateFlow(false)

    override fun theme() = theme

    override fun color() = color

    override fun pureBlack() = pureBlack

    override suspend fun setTheme(theme: ThemeSetting) = this.theme.set(theme)

    override suspend fun setColor(color: ColorSetting) = this.color.set(color)

    override suspend fun setPureBlack(on: Boolean) = pureBlack.set(on)

    private fun <T> MutableStateFlow<T>.set(picked: T): Result<Unit> {
        failure?.let { return Result.failure(it) }
        value = picked
        return Result.success(Unit)
    }
}
