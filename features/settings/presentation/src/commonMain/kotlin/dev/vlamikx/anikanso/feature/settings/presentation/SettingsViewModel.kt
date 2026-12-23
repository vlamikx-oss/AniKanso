// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.settings.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.vlamikx.anikanso.core.ui.mvi.ContractViewModel
import dev.vlamikx.anikanso.feature.settings.domain.SettingsRepository
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.coroutines.launch

/**
 * The settings, as they are kept. A pick shows once it has been written, so the screen never shows a theme the app
 * won't have after a restart.
 */
@ContributesIntoMap(AppScope::class, binding = binding<ViewModel>())
@ViewModelKey
@Inject
internal class SettingsViewModel(private val repository: SettingsRepository) :
    ContractViewModel<SettingsState, SettingsEvent, SettingsSideEffect>(SettingsState()) {

    init {
        viewModelScope.launch {
            repository.theme().collect { theme -> updateState { copy(theme = theme) } }
        }
    }

    override fun processEvent(event: SettingsEvent) {
        when (event) {
            is SettingsEvent.ThemePicked -> viewModelScope.launch {
                repository.setTheme(event.theme).onFailure { error ->
                    logger.w(error) { "Keeping the theme ${event.theme} failed." }
                }
            }

            SettingsEvent.BackClicked -> emitSideEffect(SettingsSideEffect.GoBack)
        }
    }
}
