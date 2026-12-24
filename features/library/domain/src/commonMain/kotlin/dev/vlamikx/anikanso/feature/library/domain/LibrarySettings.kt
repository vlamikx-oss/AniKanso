// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.domain

import dev.vlamikx.anikanso.core.model.MediaType
import kotlinx.coroutines.flow.Flow

/** The Library's own Settings: where it was left, and its sort. A setter that fails does so with an `AppError`. */
interface LibrarySettings {

    /** What the Library opens on. */
    fun selection(): Flow<LibrarySelection>

    suspend fun setType(type: MediaType): Result<Unit>

    /** Keeps [tab] as the last one opened for the [type]. */
    suspend fun setTab(type: MediaType, tab: LibraryTab): Result<Unit>

    /** Keeps [sort] for every tab of both types. */
    suspend fun setSort(sort: LibrarySort): Result<Unit>
}

/** The [type] shown, the last tab opened for each type, which may be gone by now, and the [sort] of them all. */
data class LibrarySelection(
    val type: MediaType = MediaType.ANIME,
    val tabs: Map<MediaType, LibraryTab> = emptyMap(),
    val sort: LibrarySort = LibrarySort(),
)
