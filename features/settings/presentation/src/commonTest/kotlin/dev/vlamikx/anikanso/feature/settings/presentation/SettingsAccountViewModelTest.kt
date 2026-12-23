// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.settings.presentation

import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.designsystem.component.StoredImage
import dev.vlamikx.anikanso.core.model.ScoreFormat
import dev.vlamikx.anikanso.core.model.SessionState
import dev.vlamikx.anikanso.core.model.StaffNameLanguage
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.core.model.ViewerOptionValues
import dev.vlamikx.anikanso.core.testing.FakeConnectivity
import dev.vlamikx.anikanso.core.testing.runViewModelTest
import dev.vlamikx.anikanso.core.testing.test
import dev.vlamikx.anikanso.core.ui.LoadFailure
import dev.vlamikx.anikanso.feature.auth.api.ViewerOption
import dev.vlamikx.anikanso.feature.auth.api.with
import dev.vlamikx.anikanso.feature.auth.testing.FakeSession
import dev.vlamikx.anikanso.feature.auth.testing.FakeViewerOptions
import dev.vlamikx.anikanso.feature.settings.domain.Account
import dev.vlamikx.anikanso.feature.settings.testing.FakeDeviceSettings
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** The Account section: who is logged in, and changing what they chose on AniList. */
@OptIn(ExperimentalCoroutinesApi::class) // `runCurrent`.
class SettingsAccountViewModelTest {

    private val session = FakeSession(LoggedIn)
    private val connectivity = FakeConnectivity()
    private val accounts = FakeAccountRepository(TestAccount)

    // Nothing reaches `accounts` by itself: the page may not wait for the database to show what was saved.
    private val viewerOptions = FakeViewerOptions()

    private val changes = listOf(
        ViewerOption.Titles(TitleLanguage.NATIVE),
        ViewerOption.Names(StaffNameLanguage.NATIVE),
        ViewerOption.Scores(ScoreFormat.POINT_3),
        ViewerOption.AdultContent(shown = true),
    )

    @Test
    fun showsTheViewerAndFollowsThem() = runViewModelTest {
        val viewModel = shownViewModel()
        assertEquals(
            AccountState("Viewer", avatar = null, keptWithoutKeyring = false, TestAccount.options, lock = null),
            viewModel.state.value.account,
        )

        accounts.account.value = TestAccount.copy(name = "Renamed", avatarMedium = "m")
        session.keptWithoutKeyring.value = true
        runCurrent()

        val account = viewModel.state.value.account
        assertEquals("Renamed", account?.name)
        assertEquals(StoredImage.portrait("m", null), account?.avatar)
        assertEquals(true, account?.keptWithoutKeyring)
        assertEquals(emptyList(), viewerOptions.asked)
    }

    @Test
    fun aGuestHasNoAccount() = runViewModelTest {
        session.state.value = SessionState.Guest

        assertNull(shownViewModel().state.value.account)
    }

    @Test
    fun aPickShowsAtOnceAndStaysOnceItIsSaved() = runViewModelTest {
        for (option in changes) {
            val viewModel = shownViewModel()
            viewerOptions.hold()

            viewModel.onEvent(SettingsEvent.OptionPicked(option))
            assertEquals(TestAccount.options.with(option), viewModel.options)

            viewerOptions.release()
            runCurrent()
            assertEquals(TestAccount.options.with(option), viewModel.options)
        }
        assertEquals(changes, viewerOptions.asked)
    }

    @Test
    fun aPickGoesBackAndSaysSoWhenAniListDoesNotGetIt() = runViewModelTest {
        val failures = mapOf(
            FakeViewerOptions.Offline to LoadFailure.Offline,
            AppError.NotAnswering() to LoadFailure.NotAnswering,
            FakeViewerOptions.Refused to LoadFailure.Other,
        )
        for ((failure, told) in failures) {
            for (option in changes) {
                val viewModel = shownViewModel()
                viewerOptions.failure = failure
                viewerOptions.hold()
                viewModel.test {
                    awaitState()

                    viewModel.onEvent(SettingsEvent.OptionPicked(option))
                    assertEquals(TestAccount.options.with(option), awaitState().account?.options)

                    viewerOptions.release()
                    assertEquals(TestAccount.options, awaitState().account?.options)
                    assertEquals(SettingsSideEffect.ChangeFailed(option, told), awaitSideEffect())
                }
            }
        }
    }

    @Test
    fun aRefusedLoginAsksForANewOne() = runViewModelTest {
        viewerOptions.failure = FakeViewerOptions.Lapsed
        val viewModel = shownViewModel()
        viewModel.test {
            awaitState()

            viewModel.onEvent(SettingsEvent.OptionPicked(changes.first()))

            assertEquals(TestAccount.options.with(changes.first()), awaitState().account?.options)
            assertEquals(TestAccount.options, awaitState().account?.options)
            assertEquals(SettingsSideEffect.ChangeNeedsLogin, awaitSideEffect())
        }
    }

    @Test
    fun aFailedPickLeavesALaterOneAlone() = runViewModelTest {
        val viewModel = shownViewModel()
        viewerOptions.failure = FakeViewerOptions.Offline
        viewerOptions.hold()
        viewModel.onEvent(SettingsEvent.OptionPicked(ViewerOption.Scores(ScoreFormat.POINT_3)))
        runCurrent()
        viewerOptions.release()
        viewerOptions.failure = null
        viewerOptions.hold()

        viewModel.onEvent(SettingsEvent.OptionPicked(ViewerOption.AdultContent(shown = true)))
        runCurrent()

        assertEquals(true, viewModel.options?.displayAdultContent)
        viewerOptions.release()
        runCurrent()
        assertEquals(true, viewModel.options?.displayAdultContent)
    }

    /** The rows are disabled, and a late "Retry" sends nothing either. */
    @Test
    fun nothingIsSentOfflineOrOnALapsedSession() = runViewModelTest {
        val viewModel = shownViewModel()
        viewModel.test {
            assertNull(awaitState().account?.lock)

            connectivity.online.value = false
            assertEquals(OptionsLock.Offline, awaitState().account?.lock)
            viewModel.onEvent(SettingsEvent.OptionPicked(changes.first()))
            assertEquals(SettingsSideEffect.ChangeFailed(changes.first(), LoadFailure.Offline), awaitSideEffect())

            // Being logged out matters more: a connection alone wouldn't help.
            session.state.value = SessionState.Lapsed(viewerId = 7)
            assertEquals(OptionsLock.LoggedOut, awaitState().account?.lock)
            viewModel.onEvent(SettingsEvent.OptionPicked(changes.first()))
            assertEquals(SettingsSideEffect.ChangeNeedsLogin, awaitSideEffect())

            session.state.value = LoggedIn
            assertEquals(OptionsLock.Offline, awaitState().account?.lock)
            connectivity.online.value = true
            assertNull(awaitState().account?.lock)
        }
        assertEquals(TestAccount.options, viewModel.options)
        assertEquals(emptyList(), viewerOptions.asked)
    }

    @Test
    fun theRestIsOnAniListsWebsite() = runViewModelTest {
        val viewModel = shownViewModel()
        viewModel.test {
            awaitState()

            viewModel.onEvent(SettingsEvent.MoreOnAniListClicked)

            assertEquals(SettingsSideEffect.OpenPage("https://anilist.co/settings"), awaitSideEffect())
        }
    }

    private val SettingsViewModel.options get() = state.value.account?.options

    private fun TestScope.shownViewModel() = SettingsViewModel(
        session,
        connectivity,
        accounts,
        viewerOptions,
        FakeSettingsRepository(),
        FakeDeviceSettings(),
    ).also { runCurrent() }
}

internal val LoggedIn = SessionState.LoggedIn(viewerId = 7)

internal val TestAccount = Account(
    name = "Viewer",
    avatarMedium = null,
    avatarLarge = null,
    options = ViewerOptionValues(
        titleLanguage = TitleLanguage.ROMAJI,
        staffNameLanguage = StaffNameLanguage.ROMAJI_WESTERN,
        scoreFormat = ScoreFormat.POINT_10,
        displayAdultContent = false,
    ),
)
