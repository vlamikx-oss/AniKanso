// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.presentation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import dev.vlamikx.anikanso.core.ui.AppMessage
import dev.vlamikx.anikanso.core.ui.AppMessages
import dev.vlamikx.anikanso.core.ui.MessageAction
import dev.vlamikx.anikanso.core.ui.MessageText
import dev.vlamikx.anikanso.core.ui.mvi.CollectSideEffects
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.Res
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.completed_title
import dev.vlamikx.anikanso.feature.library.presentation.generated.resources.rate
import dev.zacsweers.metrox.viewmodel.metroViewModel
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.minutes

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

            is LibrarySideEffect.Completed ->
                messages.post(sideEffect.toMessage(onRate = { open.editEntry(sideEffect.mediaId) }))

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

internal fun LibrarySideEffect.Completed.toMessage(onRate: () -> Unit) = AppMessage(
    text = MessageText.Plain(Res.string.completed_title, listOf(title)),
    action = if (scored) null else MessageAction(Res.string.rate, onRate),
)

/** Calls [action] when the screen comes into view, and each minute that it stays there. */
@Composable
private fun EveryMinuteOnScreen(action: () -> Unit) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val currentAction by rememberUpdatedState(action)
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                currentAction()
                delay(1.minutes)
            }
        }
    }
}
