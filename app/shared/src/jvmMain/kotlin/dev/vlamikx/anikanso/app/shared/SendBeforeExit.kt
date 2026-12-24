// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.app.shared

import co.touchlab.kermit.Logger
import dev.vlamikx.anikanso.core.common.runSuspendCatching
import dev.vlamikx.anikanso.feature.library.api.LibraryOutbox
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.seconds

/** How long the process stays for the Viewer's edits once its window is closed. */
private val ExitGrace = 5.seconds

/**
 * Sends the Viewer's edits before the process exits, for as long as [ExitGrace] at most (ADR-0071). What isn't sent by
 * then waits for the next launch. Whatever goes wrong, it returns.
 */
internal suspend fun LibraryOutbox.sendBeforeExit() {
    withTimeoutOrNull(ExitGrace) {
        runSuspendCatching { if (pending.first() != null) flush() }
            .onFailure { log.w(it) { "The edits couldn't be sent before the exit" } }
    }
}

private val log = Logger.withTag("Outbox")
