// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.auth.presentation

import dev.vlamikx.anikanso.feature.auth.api.LoginRedirects
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn

/**
 * The one login that waits for AniList's answer, if any does. It is in memory alone, so an answer that arrives after the
 * process died is dropped (ADR-0069). Only the main thread uses it.
 */
@SingleIn(AppScope::class)
@Inject
internal class WaitingLogin : LoginRedirects {

    private var onRedirect: ((String) -> Unit)? = null

    /** Calls [onRedirect] with the next redirect, once. It takes the place of a login that waited before. */
    fun expect(onRedirect: (String) -> Unit) {
        this.onRedirect = onRedirect
    }

    /** Stops waiting, unless another login than that of [onRedirect] waits by now. */
    fun stop(onRedirect: (String) -> Unit) {
        if (this.onRedirect === onRedirect) this.onRedirect = null
    }

    override fun arrived(uri: String) {
        val waiting = onRedirect ?: return
        onRedirect = null
        waiting(uri)
    }
}

/** Gives redirects to the one [WaitingLogin], which the graph keeps apart: it is `internal`, and this module's own. */
@ContributesBinding(AppScope::class)
@Inject
internal class WaitingLoginRedirects(waitingLogin: WaitingLogin) : LoginRedirects by waitingLogin
