// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.settings.presentation

import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.model.ListLayout
import dev.vlamikx.anikanso.core.model.SessionState
import dev.vlamikx.anikanso.core.model.VoiceActorLanguage
import dev.vlamikx.anikanso.core.testing.FakeConnectivity
import dev.vlamikx.anikanso.core.testing.runViewModelTest
import dev.vlamikx.anikanso.core.testing.test
import dev.vlamikx.anikanso.feature.auth.testing.FakeSession
import dev.vlamikx.anikanso.feature.settings.domain.ColorSetting
import dev.vlamikx.anikanso.feature.settings.domain.ThemeSetting
import dev.vlamikx.anikanso.feature.settings.testing.FakeDeviceSettings
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class) // `runCurrent`.
class SettingsViewModelTest {

    private val session = FakeSession()
    private val connectivity = FakeConnectivity()
    private val viewers = FakeSettingsViewerRepository()
    private val repository = FakeSettingsRepository()
    private val deviceSettings = FakeDeviceSettings()

    /** An event for each Setting on the page, and the choices once it was picked. */
    private val picks = listOf(
        SettingsEvent.ThemePicked(ThemeSetting.Dark) to DefaultChoices.copy(theme = ThemeSetting.Dark),
        SettingsEvent.ColorPicked(ColorSetting.Teal) to DefaultChoices.copy(color = ColorSetting.Teal),
        SettingsEvent.PureBlackSwitched(on = true) to DefaultChoices.copy(pureBlack = true),
        SettingsEvent.ListLayoutPicked(ListLayout.Compact) to DefaultChoices.copy(listLayout = ListLayout.Compact),
        SettingsEvent.VoiceActorLanguagePicked(VoiceActorLanguage.GERMAN) to
            DefaultChoices.copy(voiceActorLanguage = VoiceActorLanguage.GERMAN),
        SettingsEvent.BlurAdultCoversSwitched(on = false) to DefaultChoices.copy(blurAdultCovers = false),
    )

    @Test
    fun showsWhatTheUserPickedBefore() = runViewModelTest {
        repository.theme.value = ThemeSetting.Dark
        repository.color.value = ColorSetting.Pink
        repository.pureBlack.value = true
        deviceSettings.listLayout.value = ListLayout.Compact
        deviceSettings.voiceActorLanguage.value = VoiceActorLanguage.KOREAN
        deviceSettings.blurAdultCovers.value = false
        val picked = SettingsChoices(
            theme = ThemeSetting.Dark,
            color = ColorSetting.Pink,
            pureBlack = true,
            listLayout = ListLayout.Compact,
            voiceActorLanguage = VoiceActorLanguage.KOREAN,
            blurAdultCovers = false,
        )

        viewModel().test {
            assertEquals(SettingsState(guest = true, version = PREVIEW_VERSION, choices = null), awaitState())
            assertEquals(SettingsState(guest = true, version = PREVIEW_VERSION, choices = picked), awaitState())
        }
    }

    @Test
    fun aPickIsKeptAndShown() = runViewModelTest {
        for ((event, expected) in picks) {
            val repository = FakeSettingsRepository()
            val viewModel = viewModel(repository, FakeDeviceSettings())
            runCurrent()

            viewModel.onEvent(event)
            runCurrent()

            assertEquals(expected, viewModel.state.value.choices, "$event")
        }
    }

    @Test
    fun keepsShowingWhatIsKeptWhenAPickFails() = runViewModelTest {
        repository.failure = AppError.Unknown()
        deviceSettings.failure = AppError.Unknown()
        val viewModel = shownViewModel()

        for ((event, _) in picks) {
            viewModel.onEvent(event)
            runCurrent()

            assertEquals(DefaultChoices, viewModel.state.value.choices, "$event")
        }
    }

    @Test
    fun onlyAGuestIsAskedToLogIn() = runViewModelTest {
        val viewModel = shownViewModel()
        assertEquals(true, viewModel.state.value.guest)

        for (state in listOf(SessionState.LoggedIn(viewerId = 7), SessionState.Lapsed(viewerId = 7))) {
            session.state.value = state
            runCurrent()

            assertEquals(false, viewModel.state.value.guest, "$state")
        }
    }

    @Test
    fun theButtonsLeadOut() = runViewModelTest {
        val viewModel = shownViewModel()

        viewModel.test {
            awaitState()

            viewModel.onEvent(SettingsEvent.LogInClicked)
            assertEquals(SettingsSideEffect.OpenLogin, awaitSideEffect())
            viewModel.onEvent(SettingsEvent.LicencesClicked)
            assertEquals(SettingsSideEffect.OpenLicences, awaitSideEffect())
            viewModel.onEvent(SettingsEvent.LogOutClicked)
            assertEquals(SettingsSideEffect.OpenLogOut, awaitSideEffect())
            viewModel.onEvent(SettingsEvent.BackClicked)
            assertEquals(SettingsSideEffect.GoBack, awaitSideEffect())
        }
    }

    @Test
    fun aboutCopiesTheVersionAndOpensItsPages() = runViewModelTest {
        val viewModel = shownViewModel()

        viewModel.test {
            assertEquals("1.2.0 (1002000)", awaitState().version)

            viewModel.onEvent(SettingsEvent.VersionClicked)
            assertEquals(SettingsSideEffect.CopyVersion("1.2.0 (1002000)"), awaitSideEffect())
            val pages = listOf(
                SettingsEvent.AboutLinkClicked(AboutLink.SourceCode) to "https://github.com/vlamikx-oss/AniKanso",
                SettingsEvent.AboutLinkClicked(AboutLink.PrivacyPolicy) to
                    "https://github.com/vlamikx-oss/AniKanso/blob/main/PRIVACY.md",
                SettingsEvent.AboutLinkClicked(AboutLink.ReportProblem) to aboutApp().urlOf(AboutLink.ReportProblem),
            )
            for ((event, page) in pages) {
                viewModel.onEvent(event)
                assertEquals(SettingsSideEffect.OpenPage(page), awaitSideEffect(), "$event")
            }
        }
    }

    private fun TestScope.shownViewModel() = viewModel().also { runCurrent() }

    private fun viewModel(
        repository: FakeSettingsRepository = this.repository,
        deviceSettings: FakeDeviceSettings = this.deviceSettings,
    ) = settingsViewModel(session, connectivity, viewers, repository = repository, deviceSettings = deviceSettings)
}
