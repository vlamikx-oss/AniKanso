// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.media.presentation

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
import dev.vlamikx.anikanso.core.ui.EveryMinuteOnScreen
import dev.vlamikx.anikanso.core.ui.copyIfPossible
import dev.vlamikx.anikanso.core.ui.mvi.CollectSideEffects
import dev.vlamikx.anikanso.core.ui.offerRetry
import dev.vlamikx.anikanso.core.ui.openIfPossible
import dev.vlamikx.anikanso.core.ui.systemConfirmsCopies
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.Res
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.link_copied
import dev.vlamikx.anikanso.feature.media.presentation.generated.resources.not_on_anilist
import dev.zacsweers.metrox.viewmodel.assistedMetroViewModel
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString

/** Connects Media details of [mediaId] to its ViewModel, and does what its side effects ask for. */
@Composable
internal fun MediaRoute(
    mediaId: Int,
    onBack: () -> Unit,
    onLogIn: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: MediaViewModel = assistedMetroViewModel<MediaViewModel, MediaViewModel.Factory> { create(mediaId) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbars = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val uriHandler = LocalUriHandler.current
    val clipboard = LocalClipboard.current
    val shareLink = rememberShareLink()

    EveryMinuteOnScreen { viewModel.onEvent(MediaEvent.MinutePassed) }
    viewModel.sideEffects.CollectSideEffects { sideEffect ->
        // Launched, so that a snackbar that is showing doesn't hold back the side effects after it.
        scope.launch {
            when (sideEffect) {
                is MediaSideEffect.RefreshFailed -> if (snackbars.offerRetry(sideEffect.failure)) {
                    viewModel.onEvent(MediaEvent.Refresh)
                }

                MediaSideEffect.GoneFromAniList -> snackbars.say(getString(Res.string.not_on_anilist))

                MediaSideEffect.GoBack -> onBack()

                is MediaSideEffect.OpenPage -> uriHandler.openIfPossible(sideEffect.url)

                is MediaSideEffect.ShareLink -> if (shareLink != null) {
                    shareLink(sideEffect.url)
                } else if (clipboard.copyIfPossible(sideEffect.url) && !systemConfirmsCopies) {
                    snackbars.say(getString(Res.string.link_copied))
                }

                MediaSideEffect.OpenLogin -> onLogIn()

                MediaSideEffect.OpenSettings -> onOpenSettings()
            }
        }
    }

    MediaScreen(
        state = state,
        onEvent = viewModel::onEvent,
        modifier = modifier,
        canShare = shareLink != null,
        snackbarHost = { SnackbarHost(snackbars) },
    )
}

/** Shows [message] in place of an older one. */
private suspend fun SnackbarHostState.say(message: String) {
    currentSnackbarData?.dismiss()
    showSnackbar(message)
}
