// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.settings.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.vlamikx.anikanso.core.model.SessionState
import dev.vlamikx.anikanso.core.ui.mvi.ContractViewModel
import dev.vlamikx.anikanso.feature.auth.api.Session
import dev.vlamikx.anikanso.feature.settings.api.DeviceSettings
import dev.vlamikx.anikanso.feature.settings.domain.SettingsRepository
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/**
 * The settings, as they are kept: how the app looks in [repository], and what other Features read in [deviceSettings].
 * A pick shows once it has been written, so the page never shows a choice the app won't have after a restart.
 */
@ContributesIntoMap(AppScope::class, binding = binding<ViewModel>())
@ViewModelKey
@Inject
internal class SettingsViewModel(
    session: Session,
    private val repository: SettingsRepository,
    private val deviceSettings: DeviceSettings,
) : ContractViewModel<SettingsState, SettingsEvent, SettingsSideEffect>(
    SettingsState(guest = session.state.value == SessionState.Guest),
) {

    init {
        viewModelScope.launch {
            session.state.collect { sessionState -> updateState { copy(guest = sessionState == SessionState.Guest) } }
        }
        viewModelScope.launch {
            combine(
                repository.theme(),
                repository.color(),
                repository.pureBlack(),
                deviceSettings.listLayout,
                deviceSettings.voiceActorLanguage,
                ::SettingsChoices,
            ).collect { choices -> updateState { copy(choices = choices) } }
        }
    }

    override fun processEvent(event: SettingsEvent) {
        when (event) {
            is SettingsEvent.ThemePicked -> keep("theme") { repository.setTheme(event.theme) }

            is SettingsEvent.ColorPicked -> keep("colour") { repository.setColor(event.color) }

            is SettingsEvent.PureBlackSwitched -> keep("Pure black") { repository.setPureBlack(event.on) }

            is SettingsEvent.ListLayoutPicked -> keep("list layout") { deviceSettings.setListLayout(event.layout) }

            is SettingsEvent.VoiceActorLanguagePicked ->
                keep("voice actor language") { deviceSettings.setVoiceActorLanguage(event.language) }

            SettingsEvent.LogInClicked -> emitSideEffect(SettingsSideEffect.OpenLogin)

            SettingsEvent.BackClicked -> emitSideEffect(SettingsSideEffect.GoBack)
        }
    }

    private fun keep(name: String, write: suspend () -> Result<Unit>) {
        viewModelScope.launch {
            write().onFailure { error -> logger.w(error) { "Keeping the picked $name failed." } }
        }
    }
}
