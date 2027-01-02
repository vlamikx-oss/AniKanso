// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.profile.presentation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation3.runtime.NavKey
import dev.vlamikx.anikanso.core.ui.AppMessage
import dev.vlamikx.anikanso.core.ui.AppMessages
import dev.vlamikx.anikanso.core.ui.MessageAction
import dev.vlamikx.anikanso.core.ui.MessageText
import dev.vlamikx.anikanso.core.ui.job
import dev.vlamikx.anikanso.core.ui.logInToSaveMessage
import dev.vlamikx.anikanso.core.ui.mvi.CollectSideEffects
import dev.vlamikx.anikanso.core.ui.refreshFailedMessage
import dev.vlamikx.anikanso.feature.auth.api.LoginKey
import dev.vlamikx.anikanso.feature.credits.api.personKey
import dev.vlamikx.anikanso.feature.media.api.MediaKey
import dev.vlamikx.anikanso.feature.profile.presentation.generated.resources.Res
import dev.vlamikx.anikanso.feature.profile.presentation.generated.resources.log_in
import dev.vlamikx.anikanso.feature.profile.presentation.generated.resources.log_in_to_refresh
import dev.zacsweers.metrox.viewmodel.metroViewModel

/** Connects Favourites to its ViewModel, and does what its side effects ask for. */
@Composable
internal fun FavouritesRoute(
    messages: AppMessages,
    onBack: () -> Unit,
    onOpen: (NavKey) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: FavouritesViewModel = metroViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    LifecycleEventEffect(Lifecycle.Event.ON_START) { viewModel.onEvent(FavouritesEvent.Shown) }
    viewModel.sideEffects.CollectSideEffects { sideEffect ->
        when (sideEffect) {
            is FavouritesSideEffect.RefreshFailed ->
                messages.post(
                    refreshFailedMessage(sideEffect.failure, viewModel) {
                        viewModel.onEvent(FavouritesEvent.Refresh)
                    },
                )

            FavouritesSideEffect.LogInToRefresh -> messages.post(
                AppMessage(
                    text = MessageText.Plain(Res.string.log_in_to_refresh),
                    action = MessageAction(Res.string.log_in) { onOpen(LoginKey) },
                    owner = viewModel.job,
                ),
            )

            is FavouritesSideEffect.EditOrderFailed ->
                messages.post(
                    refreshFailedMessage(sideEffect.failure, viewModel) {
                        viewModel.onEvent(FavouritesEvent.EditOrderClicked)
                    },
                )

            FavouritesSideEffect.LogInToSave -> messages.post(logInToSaveMessage(viewModel.job) { onOpen(LoginKey) })

            is FavouritesSideEffect.OpenMedia -> onOpen(MediaKey(sideEffect.id))

            is FavouritesSideEffect.OpenPerson -> onOpen(personKey(sideEffect.kind, sideEffect.id))

            FavouritesSideEffect.OpenLogin -> onOpen(LoginKey)

            FavouritesSideEffect.GoBack -> onBack()
        }
    }

    FavouritesScreen(state = state, onEvent = viewModel::onEvent, modifier = modifier)
}
