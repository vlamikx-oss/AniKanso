// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.ui

import co.touchlab.kermit.Logger
import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.common.DispatcherProvider
import dev.vlamikx.anikanso.core.resources.generated.resources.Res
import dev.vlamikx.anikanso.core.resources.generated.resources.favourite_failed
import dev.vlamikx.anikanso.core.resources.generated.resources.log_in
import dev.vlamikx.anikanso.core.resources.generated.resources.log_in_to_save
import dev.vlamikx.anikanso.core.resources.generated.resources.retry
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Does what a tap on a heart asks for, and says so if it fails. The Composition root makes the only one, which lives as
 * long as the app: the page may have closed by the time AniList refuses. Call it from the main thread.
 *
 * [isLapsed] tells whether AniList no longer accepts the Viewer's login, so that nothing can be saved.
 */
class HeartTaps(
    private val messages: AppMessages,
    dispatchers: DispatcherProvider,
    private val isLapsed: () -> Boolean,
) {
    private val scope = CoroutineScope(SupervisorJob() + dispatchers.main)

    /** For each heart, what the offer to try its last toggle again lives in. */
    private val offers = mutableMapOf<Any, Job>()

    /**
     * Runs [toggle] for the heart of [target]. If it fails, a message offers to try again, until that heart is tapped once
     * more: "Retry" would then undo that. [onLapsed] is called instead when the Viewer has to log in again.
     */
    fun tap(target: Any, toggle: suspend () -> Result<Unit>, onLapsed: () -> Unit) {
        offers.remove(target)?.cancel()
        if (isLapsed()) return onLapsed()
        val offer = Job()
        offers[target] = offer
        scope.launch {
            toggle().onFailure { failure ->
                log.w(failure) { "Toggling a Favourite failed." }
                if (failure is AppError.TokenRefused) {
                    onLapsed()
                } else {
                    messages.post(failedMessage(offer) { tap(target, toggle, onLapsed) })
                }
            }
        }
    }

    private fun failedMessage(offer: Job, onRetry: () -> Unit) = AppMessage(
        text = MessageText.Plain(Res.string.favourite_failed),
        action = MessageAction(Res.string.retry, onRetry),
        owner = offer,
        replacesSameText = true,
    )
}

/** Says that the Viewer has to log in again before what they did can be saved. It goes with the page of [owner]. */
fun logInToSaveMessage(owner: Job, onLogIn: () -> Unit) = AppMessage(
    text = MessageText.Plain(Res.string.log_in_to_save),
    action = MessageAction(Res.string.log_in, onLogIn),
    owner = owner,
    replacesSameText = true,
)

private val log = Logger.withTag("HeartTaps")
