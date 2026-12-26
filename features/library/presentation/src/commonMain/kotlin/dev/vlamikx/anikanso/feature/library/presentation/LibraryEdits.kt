// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.presentation

import dev.vlamikx.anikanso.feature.library.api.IncrementResult
import dev.vlamikx.anikanso.feature.library.api.LibraryEntryActions
import dev.vlamikx.anikanso.feature.library.api.LibraryOutbox
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.transformLatest
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes

/** What the Viewer changes in the Library, and what of it AniList doesn't have yet. */
@Inject
internal class LibraryEdits(private val actions: LibraryEntryActions, outbox: LibraryOutbox, clock: Clock) {
    /** How many changes wait, or 0 until the oldest has waited for [QuietWait]: most are sent before that. */
    @OptIn(ExperimentalCoroutinesApi::class) // `transformLatest`.
    val waiting: Flow<Int> = outbox.pending.transformLatest { pending ->
        if (pending == null) {
            emit(0)
        } else {
            val left = pending.oldestEditedAt + QuietWait - clock.now()
            if (left > Duration.ZERO) {
                emit(0)
                // Never longer, even if the device's clock was set back since the edit.
                delay(minOf(left, QuietWait))
            }
            emit(pending.count)
        }
    }

    /** Logs one more episode or chapter of the media [mediaId], and says what came of it. */
    suspend fun plusOne(mediaId: Int): IncrementResult = actions.incrementProgress(mediaId)
}

private val QuietWait = 1.minutes
