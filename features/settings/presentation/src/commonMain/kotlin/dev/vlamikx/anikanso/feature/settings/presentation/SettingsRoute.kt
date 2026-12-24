// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.settings.presentation

import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalUriHandler
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.vlamikx.anikanso.core.resources.generated.resources.retry
import dev.vlamikx.anikanso.core.ui.LoadFailure
import dev.vlamikx.anikanso.core.ui.copyIfPossible
import dev.vlamikx.anikanso.core.ui.mvi.CollectSideEffects
import dev.vlamikx.anikanso.core.ui.offer
import dev.vlamikx.anikanso.core.ui.openIfPossible
import dev.vlamikx.anikanso.core.ui.systemConfirmsCopies
import dev.vlamikx.anikanso.feature.settings.presentation.generated.resources.Res
import dev.vlamikx.anikanso.feature.settings.presentation.generated.resources.change_failed
import dev.vlamikx.anikanso.feature.settings.presentation.generated.resources.change_failed_logged_out
import dev.vlamikx.anikanso.feature.settings.presentation.generated.resources.change_failed_not_answering
import dev.vlamikx.anikanso.feature.settings.presentation.generated.resources.change_failed_offline
import dev.vlamikx.anikanso.feature.settings.presentation.generated.resources.log_in
import dev.vlamikx.anikanso.feature.settings.presentation.generated.resources.version_copied
import dev.zacsweers.metrox.viewmodel.metroViewModel
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString
import dev.vlamikx.anikanso.core.resources.generated.resources.Res as CoreRes

/** Connects the settings screen to its ViewModel, and does what its side effects ask for. */
@Composable
internal fun SettingsRoute(
    onBack: () -> Unit,
    onLogIn: () -> Unit,
    onOpenLicences: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = metroViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbars = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val uriHandler = LocalUriHandler.current
    val clipboard = LocalClipboard.current

    viewModel.sideEffects.CollectSideEffects { sideEffect ->
        // Launched, so that a snackbar that is showing doesn't hold back the side effects after it.
        scope.launch {
            when (sideEffect) {
                SettingsSideEffect.GoBack -> onBack()

                SettingsSideEffect.OpenLogin -> onLogIn()

                SettingsSideEffect.OpenLicences -> onOpenLicences()

                is SettingsSideEffect.OpenPage -> uriHandler.openIfPossible(sideEffect.url)

                is SettingsSideEffect.CopyVersion ->
                    if (clipboard.copyIfPossible(sideEffect.version) && !systemConfirmsCopies) {
                        snackbars.currentSnackbarData?.dismiss()
                        snackbars.showSnackbar(getString(Res.string.version_copied))
                    }

                is SettingsSideEffect.ChangeFailed -> {
                    val message = getString(sideEffect.failure.changeMessage)
                    if (snackbars.offer(message, getString(CoreRes.string.retry))) {
                        viewModel.onEvent(SettingsEvent.OptionPicked(sideEffect.option))
                    }
                }

                SettingsSideEffect.ChangeNeedsLogin -> {
                    val message = getString(Res.string.change_failed_logged_out)
                    if (snackbars.offer(message, getString(Res.string.log_in))) onLogIn()
                }
            }
        }
    }

    SettingsScreen(
        state = state,
        onEvent = viewModel::onEvent,
        modifier = modifier,
        snackbarHost = { SnackbarHost(snackbars) },
    )
}

private val LoadFailure.changeMessage: StringResource
    get() = when (this) {
        LoadFailure.Offline -> Res.string.change_failed_offline
        LoadFailure.NotAnswering -> Res.string.change_failed_not_answering
        LoadFailure.Other -> Res.string.change_failed
    }
