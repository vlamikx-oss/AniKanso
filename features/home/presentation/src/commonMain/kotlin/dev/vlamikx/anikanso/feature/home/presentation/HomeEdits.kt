// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.home.presentation

import dev.vlamikx.anikanso.feature.library.api.IncrementResult
import dev.vlamikx.anikanso.feature.library.api.LibraryEntryActions
import dev.vlamikx.anikanso.feature.library.api.LibraryOutbox
import dev.vlamikx.anikanso.feature.library.api.waitingChanges
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.flow.Flow
import kotlin.time.Clock

/** What the Viewer changes on Home, and what of the Library's changes AniList doesn't have yet. */
@Inject
internal class HomeEdits(private val actions: LibraryEntryActions, outbox: LibraryOutbox, clock: Clock) {

    /** How many changes wait, once the Viewer should hear of them. */
    val waiting: Flow<Int> = outbox.waitingChanges(clock)

    /** Logs one more episode or chapter of the media [mediaId], and says what came of it. */
    suspend fun plusOne(mediaId: Int): IncrementResult = actions.incrementProgress(mediaId)
}
