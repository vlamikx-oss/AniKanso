// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.profile.presentation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.ui.AppMessage
import dev.vlamikx.anikanso.core.ui.AppMessages
import dev.vlamikx.anikanso.core.ui.MessageAction
import dev.vlamikx.anikanso.core.ui.MessageText
import dev.vlamikx.anikanso.core.ui.job
import dev.vlamikx.anikanso.core.ui.mvi.CollectSideEffects
import dev.vlamikx.anikanso.core.ui.openIfPossible
import dev.vlamikx.anikanso.core.ui.refreshFailedMessage
import dev.vlamikx.anikanso.feature.profile.presentation.generated.resources.Res
import dev.vlamikx.anikanso.feature.profile.presentation.generated.resources.log_in
import dev.vlamikx.anikanso.feature.profile.presentation.generated.resources.log_in_to_refresh
import dev.zacsweers.metrox.viewmodel.metroViewModel

/** Connects Profile to its ViewModel, and does what its side effects ask for. */
@Composable
internal fun ProfileRoute(
    messages: AppMessages,
    onOpenSettings: () -> Unit,
    onLogIn: () -> Unit,
    onOpenFavourites: () -> Unit,
    onOpenStats: (MediaType) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ProfileViewModel = metroViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val uriHandler = LocalUriHandler.current

    LifecycleEventEffect(Lifecycle.Event.ON_START) { viewModel.onEvent(ProfileEvent.Shown) }
    viewModel.sideEffects.CollectSideEffects { sideEffect ->
        when (sideEffect) {
            is ProfileSideEffect.RefreshFailed ->
                messages.post(
                    refreshFailedMessage(sideEffect.failure, viewModel) {
                        viewModel.onEvent(ProfileEvent.Refresh)
                    },
                )

            ProfileSideEffect.LogInToRefresh -> messages.post(
                AppMessage(
                    text = MessageText.Plain(Res.string.log_in_to_refresh),
                    action = MessageAction(Res.string.log_in, onLogIn),
                    owner = viewModel.job,
                ),
            )

            ProfileSideEffect.OpenSettings -> onOpenSettings()

            ProfileSideEffect.OpenLogin -> onLogIn()

            ProfileSideEffect.OpenFavourites -> onOpenFavourites()

            is ProfileSideEffect.OpenStats -> onOpenStats(sideEffect.type)

            is ProfileSideEffect.OpenPage -> uriHandler.openIfPossible(sideEffect.url)
        }
    }

    ProfileScreen(
        state = state,
        onEvent = viewModel::onEvent,
        modifier = modifier,
    )
}
