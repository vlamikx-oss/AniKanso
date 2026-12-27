// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.presentation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.vlamikx.anikanso.core.ui.AppMessages
import dev.vlamikx.anikanso.core.ui.EveryMinuteOnScreen
import dev.vlamikx.anikanso.core.ui.media.completedMessage
import dev.vlamikx.anikanso.core.ui.mvi.CollectSideEffects
import dev.zacsweers.metrox.viewmodel.metroViewModel

/** What the Library leads to. */
@Immutable
internal class LibraryLinks(
    val login: () -> Unit,
    val media: (mediaId: Int) -> Unit,
    val editEntry: (mediaId: Int) -> Unit,
    val discover: () -> Unit,
)

/**
 * Connects the Library to its ViewModel, and does what its side effects ask for. [picks] is how many times the Library
 * has been picked in the navigation bar or rail, and [open] is where it leads.
 */
@Composable
internal fun LibraryRoute(
    messages: AppMessages,
    picks: Int,
    open: LibraryLinks,
    modifier: Modifier = Modifier,
    viewModel: LibraryViewModel = metroViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    SideEffect(picks) { viewModel.onEvent(LibraryEvent.Shown(picks)) }
    EveryMinuteOnScreen { viewModel.onEvent(LibraryEvent.MinutePassed) }

    viewModel.sideEffects.CollectSideEffects { sideEffect ->
        when (sideEffect) {
            is LibrarySideEffect.OpenMedia -> open.media(sideEffect.mediaId)

            is LibrarySideEffect.OpenEditEntry -> open.editEntry(sideEffect.mediaId)

            is LibrarySideEffect.Completed -> messages.post(
                completedMessage(sideEffect.title, sideEffect.scored, onRate = { open.editEntry(sideEffect.mediaId) }),
            )

            LibrarySideEffect.OpenLogin -> open.login()

            LibrarySideEffect.OpenDiscover -> open.discover()
        }
    }

    LibraryScreen(
        state = state,
        onEvent = viewModel::onEvent,
        modifier = modifier,
    )
}
