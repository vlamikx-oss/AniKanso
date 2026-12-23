// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.domain

import dev.vlamikx.anikanso.core.model.MediaType
import kotlinx.coroutines.flow.Flow

/** The Viewer's Library as this device has it. Reading it sends no request: a Sync brings what changed. */
interface LibraryRepository {

    /**
     * The Library of the [type] with [tab] open, or with the first tab when that one isn't there, now and each time it
     * changes. Null until the Library has been fetched once.
     */
    fun page(type: MediaType, tab: LibraryTab?): Flow<LibraryPage?>
}
