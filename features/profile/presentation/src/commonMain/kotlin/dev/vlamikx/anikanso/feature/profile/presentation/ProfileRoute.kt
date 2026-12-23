// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.profile.presentation

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import co.touchlab.kermit.Logger
import dev.vlamikx.anikanso.core.resources.generated.resources.retry
import dev.vlamikx.anikanso.core.ui.LoadFailure
import dev.vlamikx.anikanso.core.ui.mvi.CollectSideEffects
import dev.vlamikx.anikanso.feature.profile.presentation.generated.resources.Res
import dev.vlamikx.anikanso.feature.profile.presentation.generated.resources.log_in
import dev.vlamikx.anikanso.feature.profile.presentation.generated.resources.log_in_to_refresh
import dev.vlamikx.anikanso.feature.profile.presentation.generated.resources.refresh_failed
import dev.vlamikx.anikanso.feature.profile.presentation.generated.resources.refresh_failed_not_answering
import dev.vlamikx.anikanso.feature.profile.presentation.generated.resources.refresh_failed_offline
import dev.zacsweers.metrox.viewmodel.metroViewModel
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.getString
import dev.vlamikx.anikanso.core.resources.generated.resources.Res as SharedRes

/** Connects Profile to its ViewModel, and does what its side effects ask for. */
@Composable
internal fun ProfileRoute(
    onOpenSettings: () -> Unit,
    onLogIn: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ProfileViewModel = metroViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbars = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val uriHandler = LocalUriHandler.current

    LifecycleEventEffect(Lifecycle.Event.ON_START) { viewModel.onEvent(ProfileEvent.Shown) }
    viewModel.sideEffects.CollectSideEffects { sideEffect ->
        // Launched, so that a snackbar that is showing doesn't hold back the side effects after it.
        scope.launch {
            when (sideEffect) {
                is ProfileSideEffect.RefreshFailed -> if (snackbars.offerRetry(sideEffect.failure)) {
                    viewModel.onEvent(ProfileEvent.Refresh)
                }

                ProfileSideEffect.LogInToRefresh -> if (snackbars.offerLogin()) onLogIn()

                ProfileSideEffect.OpenSettings -> onOpenSettings()

                ProfileSideEffect.OpenLogin -> onLogIn()

                is ProfileSideEffect.OpenPage -> uriHandler.openIfPossible(sideEffect.url)
            }
        }
    }

    ProfileScreen(
        state = state,
        onEvent = viewModel::onEvent,
        modifier = modifier,
        snackbarHost = { SnackbarHost(snackbars) },
    )
}

private suspend fun SnackbarHostState.offerRetry(failure: LoadFailure): Boolean =
    offer(getString(failure.refreshMessage), getString(SharedRes.string.retry))

private suspend fun SnackbarHostState.offerLogin(): Boolean =
    offer(getString(Res.string.log_in_to_refresh), getString(Res.string.log_in))

/** Shows [message] in place of an older one, and gives whether the user picked [action]. */
private suspend fun SnackbarHostState.offer(message: String, action: String): Boolean {
    currentSnackbarData?.dismiss()
    return showSnackbar(message, action, duration = SnackbarDuration.Long) == SnackbarResult.ActionPerformed
}

/** How a snackbar says that a refresh failed. */
internal val LoadFailure.refreshMessage: StringResource
    get() = when (this) {
        LoadFailure.Offline -> Res.string.refresh_failed_offline
        LoadFailure.NotAnswering -> Res.string.refresh_failed_not_answering
        LoadFailure.Other -> Res.string.refresh_failed
    }

/** Opens [url], unless the device has nothing that opens web pages, which isn't worth a crash. */
private fun UriHandler.openIfPossible(url: String) {
    try {
        openUri(url)
    } catch (e: IllegalArgumentException) {
        Logger.withTag("ProfileRoute").w(e) { "Nothing here opens web pages." }
    }
}
