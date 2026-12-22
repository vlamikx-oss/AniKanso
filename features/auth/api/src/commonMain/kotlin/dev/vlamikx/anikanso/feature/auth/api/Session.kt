// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.auth.api

import dev.vlamikx.anikanso.core.model.SessionState
import kotlinx.coroutines.flow.StateFlow

/** The Viewer's login on this device, for every Feature that shows or sends something of theirs (ADR-0069). */
interface Session {

    /**
     * Who is using the app, now and each time it changes. It says Guest until the stored Session has been read, which
     * the app waits for before it draws. Code that may run before that, such as background work, asks [awaitState].
     */
    val state: StateFlow<SessionState>

    /** Who is using the app, once the stored Session has been read. */
    suspend fun awaitState(): SessionState
}
