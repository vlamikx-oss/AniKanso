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
import dev.vlamikx.anikanso.feature.settings.domain.SettingsViewer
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
    private val viewers = FakeSettingsViewerRepository(TestViewer)

    // Nothing reaches `viewers` by itself: the page may not wait for the database to show what was saved.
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
            ViewerState("Viewer", avatar = null, keptWithoutKeyring = false, TestViewer.options, lock = null),
            viewModel.state.value.viewer,
        )

        viewers.viewer.value = TestViewer.copy(name = "Renamed", avatarMedium = "m")
        session.keptWithoutKeyring.value = true
        runCurrent()

        val viewer = viewModel.state.value.viewer
        assertEquals("Renamed", viewer?.name)
        assertEquals(StoredImage.portrait("m", null), viewer?.avatar)
        assertEquals(true, viewer?.keptWithoutKeyring)
        assertEquals(emptyList(), viewerOptions.asked)
    }

    @Test
    fun aGuestHasNoAccountSection() = runViewModelTest {
        session.state.value = SessionState.Guest

        assertNull(shownViewModel().state.value.viewer)
    }

    @Test
    fun aPickShowsAtOnceAndStaysOnceItIsSaved() = runViewModelTest {
        for (option in changes) {
            val viewModel = shownViewModel()
            viewerOptions.hold()

            viewModel.onEvent(SettingsEvent.OptionPicked(option))
            assertEquals(TestViewer.options.with(option), viewModel.options)

            viewerOptions.release()
            runCurrent()
            assertEquals(TestViewer.options.with(option), viewModel.options)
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
                    assertEquals(TestViewer.options.with(option), awaitState().viewer?.options)

                    viewerOptions.release()
                    assertEquals(TestViewer.options, awaitState().viewer?.options)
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

            assertEquals(TestViewer.options.with(changes.first()), awaitState().viewer?.options)
            assertEquals(TestViewer.options, awaitState().viewer?.options)
            assertEquals(SettingsSideEffect.ChangeNeedsLogin, awaitSideEffect())
        }
    }

    @Test
    fun aFailedPickLeavesALaterOneAlone() = runViewModelTest {
        val viewModel = shownViewModel()
        val later = listOf(ViewerOption.Scores(ScoreFormat.POINT_5), ViewerOption.AdultContent(shown = true))
        viewerOptions.hold()
        viewerOptions.failure = FakeViewerOptions.Offline
        viewModel.onEvent(SettingsEvent.OptionPicked(ViewerOption.Scores(ScoreFormat.POINT_3)))
        runCurrent()
        viewerOptions.failure = null
        later.forEach { viewModel.onEvent(SettingsEvent.OptionPicked(it)) }
        runCurrent()
        assertEquals(3, viewerOptions.asked.size)

        viewerOptions.release()
        runCurrent()

        assertEquals(later.fold(TestViewer.options) { options, option -> options.with(option) }, viewModel.options)
    }

    /** The rows are disabled, and a late "Retry" sends nothing either. */
    @Test
    fun nothingIsSentOfflineOrOnALapsedSession() = runViewModelTest {
        val viewModel = shownViewModel()
        viewModel.test {
            assertNull(awaitState().viewer?.lock)

            connectivity.online.value = false
            assertEquals(OptionsLock.Offline, awaitState().viewer?.lock)
            viewModel.onEvent(SettingsEvent.OptionPicked(changes.first()))
            assertEquals(SettingsSideEffect.ChangeFailed(changes.first(), LoadFailure.Offline), awaitSideEffect())

            // Being logged out matters more: a connection alone wouldn't help.
            session.state.value = SessionState.Lapsed(viewerId = 7)
            assertEquals(OptionsLock.LoggedOut, awaitState().viewer?.lock)
            viewModel.onEvent(SettingsEvent.OptionPicked(changes.first()))
            assertEquals(SettingsSideEffect.ChangeNeedsLogin, awaitSideEffect())

            session.state.value = LoggedIn
            assertEquals(OptionsLock.Offline, awaitState().viewer?.lock)
            connectivity.online.value = true
            assertNull(awaitState().viewer?.lock)
        }
        assertEquals(TestViewer.options, viewModel.options)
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

    private val SettingsViewModel.options get() = state.value.viewer?.options

    private fun TestScope.shownViewModel() = SettingsViewModel(
        session,
        connectivity,
        viewers,
        viewerOptions,
        FakeSettingsRepository(),
        FakeDeviceSettings(),
    ).also { runCurrent() }
}

internal val LoggedIn = SessionState.LoggedIn(viewerId = 7)

internal val TestViewer = SettingsViewer(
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
