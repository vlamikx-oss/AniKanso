// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.settings.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.common.Connectivity
import dev.vlamikx.anikanso.core.designsystem.component.StoredImage
import dev.vlamikx.anikanso.core.model.SessionState
import dev.vlamikx.anikanso.core.ui.LoadFailure
import dev.vlamikx.anikanso.core.ui.mvi.ContractViewModel
import dev.vlamikx.anikanso.feature.auth.api.Session
import dev.vlamikx.anikanso.feature.auth.api.ViewerOption
import dev.vlamikx.anikanso.feature.auth.api.ViewerOptions
import dev.vlamikx.anikanso.feature.auth.api.with
import dev.vlamikx.anikanso.feature.settings.api.DeviceSettings
import dev.vlamikx.anikanso.feature.settings.domain.SettingsRepository
import dev.vlamikx.anikanso.feature.settings.domain.SettingsViewer
import dev.vlamikx.anikanso.feature.settings.domain.SettingsViewerRepository
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoMap
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import dev.zacsweers.metrox.viewmodel.ViewModelKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/**
 * The settings, as they are kept: how the app looks in [repository], and what other Features read in [deviceSettings].
 * A pick of these shows once it has been written, so the page never shows a choice the app won't have after a restart.
 *
 * A Viewer option is saved on AniList, which takes a moment. Its pick shows at once, and goes back if AniList doesn't
 * take it.
 */
@ContributesIntoMap(AppScope::class, binding = binding<ViewModel>())
@ViewModelKey
@Inject
internal class SettingsViewModel(
    session: Session,
    connectivity: Connectivity,
    viewers: SettingsViewerRepository,
    private val viewerOptions: ViewerOptions,
    private val repository: SettingsRepository,
    private val deviceSettings: DeviceSettings,
) : ContractViewModel<SettingsState, SettingsEvent, SettingsSideEffect>(
    SettingsState(guest = session.state.value == SessionState.Guest),
) {

    /** The Viewer as the device has them. Null for a Guest. */
    private var saved: ViewerState? = null

    /** The picks that AniList doesn't have yet, the oldest first. */
    private val saving = mutableListOf<ViewerOption>()

    init {
        viewModelScope.launch {
            session.state.collect { sessionState -> updateState { copy(guest = sessionState == SessionState.Guest) } }
        }
        viewModelScope.launch {
            combine(viewers.viewer(), session.state, session.keptWithoutKeyring, connectivity.online, ::viewerState)
                .collect { viewer ->
                    saved = viewer
                    showViewer()
                }
        }
        viewModelScope.launch { choices().collect { choices -> updateState { copy(choices = choices) } } }
    }

    private fun choices(): Flow<SettingsChoices> {
        val look = combine(repository.theme(), repository.color(), repository.pureBlack(), ::Triple)
        return combine(
            look,
            deviceSettings.listLayout,
            deviceSettings.voiceActorLanguage,
            deviceSettings.blurAdultCovers,
        ) { (theme, color, pureBlack), listLayout, voiceActorLanguage, blurAdultCovers ->
            SettingsChoices(theme, color, pureBlack, listLayout, voiceActorLanguage, blurAdultCovers)
        }
    }

    override fun processEvent(event: SettingsEvent) {
        when (event) {
            is SettingsEvent.OptionPicked -> save(event.option)

            is SettingsEvent.BlurAdultCoversSwitched ->
                keep("blur of adult covers") { deviceSettings.setBlurAdultCovers(event.on) }

            SettingsEvent.MoreOnAniListClicked -> emitSideEffect(SettingsSideEffect.OpenPage(ANILIST_SETTINGS))

            SettingsEvent.LogOutClicked -> emitSideEffect(SettingsSideEffect.OpenLogOut)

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

    private fun save(option: ViewerOption) {
        val shown = currentState.viewer ?: return
        if (shown.options.shows(option)) return
        if (shown.lock != null) {
            // The rows are disabled then, so this is the snackbar's "Retry", or a pick just as the connection went.
            emitSideEffect(shown.lock.refusalOf(option))
            return
        }
        saving += option
        showViewer()
        viewModelScope.launch {
            viewerOptions.update(option)
                .onSuccess {
                    // The database says so too in a moment. Until then the page would show the old value again.
                    saved = saved?.let { viewer -> viewer.copy(options = viewer.options.with(option)) }
                }
                .onFailure { error ->
                    logger.w(error) { "AniList didn't take $option." }
                    emitSideEffect(
                        when (error) {
                            is AppError.TokenRefused -> SettingsSideEffect.ChangeNeedsLogin
                            else -> SettingsSideEffect.ChangeFailed(option, LoadFailure.of(error))
                        },
                    )
                }
            saving -= option
            showViewer()
        }
    }

    private fun showViewer() = updateState {
        copy(
            viewer = saved?.let {
                it.copy(options = saving.fold(it.options) { options, pick -> options.with(pick) })
            },
        )
    }
}

private fun OptionsLock.refusalOf(option: ViewerOption): SettingsSideEffect = when (this) {
    OptionsLock.Offline -> SettingsSideEffect.ChangeFailed(option, LoadFailure.Offline)
    OptionsLock.LoggedOut -> SettingsSideEffect.ChangeNeedsLogin
}

/** The [viewer] as the page shows it, which a Guest's page never does. */
private fun viewerState(
    viewer: SettingsViewer?,
    session: SessionState,
    keptWithoutKeyring: Boolean,
    online: Boolean,
): ViewerState? {
    if (viewer == null || session == SessionState.Guest) return null
    val hasAvatar = viewer.avatarMedium != null || viewer.avatarLarge != null
    return ViewerState(
        name = viewer.name,
        avatar = if (hasAvatar) StoredImage.portrait(viewer.avatarMedium, viewer.avatarLarge) else null,
        keptWithoutKeyring = keptWithoutKeyring,
        options = viewer.options,
        lock = when {
            session is SessionState.Lapsed -> OptionsLock.LoggedOut
            !online -> OptionsLock.Offline
            else -> null
        },
    )
}

private const val ANILIST_SETTINGS = "https://anilist.co/settings"
