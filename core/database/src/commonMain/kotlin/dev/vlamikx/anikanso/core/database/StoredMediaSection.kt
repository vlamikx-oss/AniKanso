// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.database

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.serialization.KSerializer
import kotlin.time.Instant

/** The part [section] of the media [mediaId], such as [STATS_SECTION], as `media_section` keeps it. */
class StoredMediaSection<T : Any>(
    private val mediaId: Int,
    private val section: String,
    private val serializer: KSerializer<T>,
    database: AppDatabase,
) {
    private val catalogue = database.catalogueDao()

    /**
     * What is stored, or null when there is nothing. What another version of the app stored in a way this one can't read
     * counts as nothing, so it is fetched again.
     */
    val value: Flow<StoredSnapshot<T>?> = catalogue.mediaSection(mediaId, section).distinctUntilChanged().map { row ->
        row?.let { snapshotFromJson(serializer, it.json) }?.let { StoredSnapshot(it, row.fetchedAt) }
    }

    /** Stores [value]. The media has to be stored already. */
    suspend fun store(value: T, fetchedAt: Instant) {
        catalogue.upsertSection(MediaSectionEntity(mediaId, section, snapshotToJson(serializer, value), fetchedAt))
    }
}
