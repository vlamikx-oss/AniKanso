// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.app.shared

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fitInside
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.WindowInsetsRulers
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import dev.vlamikx.anikanso.core.model.SessionState
import dev.vlamikx.anikanso.core.ui.AppMessage
import dev.vlamikx.anikanso.core.ui.AppMessages
import dev.vlamikx.anikanso.core.ui.MessageSnackbar
import dev.vlamikx.anikanso.core.ui.load
import dev.vlamikx.anikanso.feature.auth.api.Session
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.ExposeImplBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import dev.zacsweers.metro.binding
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString

/**
 * Keeps the messages until they have shown, for as long as a window is visible. [showIn] shows them, and without one
 * every message is dropped.
 */
@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class, binding = binding<AppMessages>())
@ExposeImplBinding
@Inject
class AppMessageQueue(private val session: Session) : AppMessages {

    /** The window that shows the messages, if one is visible. */
    private val visible = MutableStateFlow<Window?>(null)

    override fun post(message: AppMessage) {
        val posted = Posted(message, session.state.value.viewerId)
        if (visible.value?.add(posted) != true) message.onDismiss()
    }

    /** Shows the messages in [host] until it is cancelled, which drops the ones that are left. */
    suspend fun showIn(host: SnackbarHostState) {
        val window = Window()
        visible.value = window
        try {
            coroutineScope {
                launch {
                    session.state.collect { now ->
                        window.dropUnless {
                            it.viewerId == null ||
                                it.viewerId == now.viewerId
                        }
                    }
                }
                // When the first one goes, however it does, its snackbar is cancelled.
                window.waiting.map { it?.firstOrNull() }.distinctUntilChanged().collectLatest { first ->
                    if (first != null) show(first, host, window)
                }
            }
        } finally {
            visible.compareAndSet(window, null)
            window.close()
        }
    }

    private suspend fun show(posted: Posted, host: SnackbarHostState, window: Window) {
        val action = posted.message.action
        val result = host.showSnackbar(
            message = posted.message.text.load(),
            actionLabel = action?.let { getString(it.label) },
            duration = if (action == null) SnackbarDuration.Short else SnackbarDuration.Long,
        )
        val wasPicked = result == SnackbarResult.ActionPerformed
        if (!window.remove(posted)) return
        if (wasPicked && isStillFor(posted)) action?.run() else posted.message.onDismiss()
    }

    private fun isStillFor(posted: Posted) = posted.viewerId == null || posted.viewerId == session.state.value.viewerId

    /** A [message], and who was logged in when it was posted. */
    private class Posted(val message: AppMessage, val viewerId: Int?)

    /** The messages that a visible window has yet to show, the one that shows being the first. Null once it is closed. */
    private class Window {
        val waiting = MutableStateFlow<List<Posted>?>(emptyList())

        /** Gives false, and adds nothing, once the window is closed. */
        fun add(posted: Posted): Boolean {
            val text = posted.message.text
            val before =
                waiting.getAndUpdate { all -> all?.filter { it.message.text != text }?.plus(posted) } ?: return false
            before.filter { it.message.text == text }.forEach { it.message.onDismiss() }
            posted.message.owner?.invokeOnCompletion { dropUnless { it !== posted } }
            return true
        }

        /** Gives whether it was still there. */
        fun remove(posted: Posted): Boolean = waiting.getAndUpdate { it?.minus(posted) }.orEmpty().contains(posted)

        fun dropUnless(stays: (Posted) -> Boolean) = waiting.getAndUpdate { it?.filter(stays) }.orEmpty()
            .filterNot(stays).forEach { it.message.onDismiss() }

        fun close() = waiting.getAndUpdate { null }.orEmpty().forEach { it.message.onDismiss() }
    }
}

/** Whose data is on the device, or null for a Guest. */
private val SessionState.viewerId: Int?
    get() = when (this) {
        SessionState.Guest -> null
        is SessionState.LoggedIn -> viewerId
        is SessionState.Lapsed -> viewerId
    }

/**
 * The app's one snackbar host, over the bottom of what it is drawn on. It shows the messages while its window is visible:
 * started on Android, and neither closed nor minimised on the desktop.
 */
@Composable
internal fun BoxScope.MessageHost(messages: AppMessageQueue, modifier: Modifier = Modifier) {
    val host = remember { SnackbarHostState() }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(messages, lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) { messages.showIn(host) }
    }
    // Above the on-screen keyboard too, which the search opens with.
    Box(modifier.matchParentSize().fitInside(WindowInsetsRulers.Ime.current)) {
        // A box of its own: `fitInside` doesn't place its content again when a snackbar changes its size.
        Box(Modifier.fillMaxSize()) {
            SnackbarHost(
                hostState = host,
                modifier = Modifier.align(Alignment.BottomCenter)
                    .windowInsetsPadding(
                        ScaffoldDefaults.contentWindowInsets.only(
                            WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom,
                        ),
                    ),
            ) { shown ->
                MessageSnackbar(shown.visuals.message, shown.visuals.actionLabel, onAction = shown::performAction)
            }
        }
    }
}
