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
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.ui.AppMessage
import dev.vlamikx.anikanso.core.ui.AppMessages
import dev.vlamikx.anikanso.core.ui.MessageAction
import dev.vlamikx.anikanso.core.ui.MessageText
import dev.vlamikx.anikanso.core.ui.job
import dev.vlamikx.anikanso.core.ui.mvi.CollectSideEffects
import dev.vlamikx.anikanso.core.ui.refreshFailedMessage
import dev.vlamikx.anikanso.feature.credits.api.StaffKey
import dev.vlamikx.anikanso.feature.credits.api.StudioKey
import dev.vlamikx.anikanso.feature.discover.api.GenreSearchKey
import dev.vlamikx.anikanso.feature.discover.api.TagSearchKey
import dev.vlamikx.anikanso.feature.profile.domain.StatsGenre
import dev.vlamikx.anikanso.feature.profile.domain.StatsItem
import dev.vlamikx.anikanso.feature.profile.domain.StatsPerson
import dev.vlamikx.anikanso.feature.profile.domain.StatsStudio
import dev.vlamikx.anikanso.feature.profile.domain.StatsTag
import dev.vlamikx.anikanso.feature.profile.presentation.generated.resources.Res
import dev.vlamikx.anikanso.feature.profile.presentation.generated.resources.log_in
import dev.vlamikx.anikanso.feature.profile.presentation.generated.resources.log_in_to_refresh
import dev.zacsweers.metrox.viewmodel.assistedMetroViewModel

/** Connects the Stats of the [type] to their ViewModel, and does what its side effects ask for. */
@Composable
internal fun StatsRoute(
    messages: AppMessages,
    type: MediaType,
    onBack: () -> Unit,
    onLogIn: () -> Unit,
    onOpen: (NavKey) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: StatsViewModel = assistedMetroViewModel<StatsViewModel, StatsViewModel.Factory> { create(type) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    LifecycleEventEffect(Lifecycle.Event.ON_START) { viewModel.onEvent(StatsEvent.Shown) }
    viewModel.sideEffects.CollectSideEffects { sideEffect ->
        when (sideEffect) {
            is StatsSideEffect.RefreshFailed -> messages.post(
                refreshFailedMessage(sideEffect.failure, viewModel) { viewModel.onEvent(StatsEvent.Refresh) },
            )

            StatsSideEffect.LogInToRefresh -> messages.post(
                AppMessage(
                    text = MessageText.Plain(Res.string.log_in_to_refresh),
                    action = MessageAction(Res.string.log_in, onLogIn),
                    owner = viewModel.job,
                ),
            )

            is StatsSideEffect.OpenItem -> onOpen(sideEffect.item.key(sideEffect.type))

            StatsSideEffect.OpenLogin -> onLogIn()

            StatsSideEffect.GoBack -> onBack()
        }
    }

    StatsScreen(state = state, onEvent = viewModel::onEvent, modifier = modifier)
}

private fun StatsItem.key(type: MediaType): NavKey = when (this) {
    is StatsGenre -> GenreSearchKey(type, name)
    is StatsTag -> TagSearchKey(type, name)
    is StatsPerson -> StaffKey(id)
    is StatsStudio -> StudioKey(id)
}
