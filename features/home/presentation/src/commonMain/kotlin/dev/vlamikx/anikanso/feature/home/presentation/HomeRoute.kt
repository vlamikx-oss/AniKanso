// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.home.presentation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.vlamikx.anikanso.core.ui.AppMessages
import dev.vlamikx.anikanso.core.ui.EveryMinuteOnScreen
import dev.vlamikx.anikanso.core.ui.ReportDrawnWhen
import dev.vlamikx.anikanso.core.ui.media.completedMessage
import dev.vlamikx.anikanso.core.ui.mvi.CollectSideEffects
import dev.zacsweers.metrox.viewmodel.metroViewModel

/** What Home leads to. */
@Immutable
internal class HomeLinks(
    val login: () -> Unit,
    val discover: () -> Unit,
    val media: (mediaId: Int) -> Unit,
    val editEntry: (mediaId: Int) -> Unit,
)

/**
 * Connects Home to its ViewModel, does what its side effects ask for, and reports when Home is drawn (ADR-0077). [open]
 * is where it leads.
 */
@Composable
internal fun HomeRoute(
    messages: AppMessages,
    open: HomeLinks,
    modifier: Modifier = Modifier,
    viewModel: HomeViewModel = metroViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    // The sheet that edits an entry opens over Home, which stays on screen.
    LifecycleStartEffect(viewModel) {
        viewModel.onEvent(HomeEvent.Shown)
        onStopOrDispose {}
    }
    EveryMinuteOnScreen { viewModel.onEvent(HomeEvent.MinutePassed) }

    viewModel.sideEffects.CollectSideEffects { sideEffect ->
        when (sideEffect) {
            HomeSideEffect.OpenLogin -> open.login()

            HomeSideEffect.OpenDiscover -> open.discover()

            is HomeSideEffect.OpenMedia -> open.media(sideEffect.mediaId)

            is HomeSideEffect.OpenEditEntry -> open.editEntry(sideEffect.mediaId)

            is HomeSideEffect.Completed -> messages.post(
                completedMessage(sideEffect.title, sideEffect.scored, onRate = { open.editEntry(sideEffect.mediaId) }),
            )
        }
    }
    ReportDrawnWhen { state.isRead }

    HomeScreen(state = state, onEvent = viewModel::onEvent, modifier = modifier)
}

/** Whether this is what the database says. Placeholders are there before that, and while the first Sync runs. */
private val HomeState.isRead: Boolean
    get() = this !is HomeState.Viewer || content != HomeContent.Loading
