// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.testing

import dev.vlamikx.anikanso.feature.library.api.IncrementResult
import dev.vlamikx.anikanso.feature.library.api.LibraryEntryActions

/** Records what was asked for, and changes nothing. */
class FakeLibraryEntryActions : LibraryEntryActions {

    /** What every +1 comes to. */
    var result: IncrementResult = IncrementResult.Progressed

    private val recorded = mutableListOf<Int>()

    /** The media of every +1 so far, the oldest first. */
    val incremented: List<Int> get() = recorded.toList()

    override suspend fun incrementProgress(mediaId: Int): IncrementResult {
        recorded += mediaId
        return result
    }
}
