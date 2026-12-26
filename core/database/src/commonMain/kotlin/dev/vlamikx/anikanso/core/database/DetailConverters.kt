// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.database

import androidx.room3.ColumnTypeConverter
import kotlinx.serialization.json.Json

/** Keeps the lists of a [MediaDetailEntity] as JSON. */
internal object DetailConverters {

    /** Skips a field that a later version of the app stopped reading. */
    private val Details = Json { ignoreUnknownKeys = true }

    @ColumnTypeConverter
    fun tagsToJson(tags: List<StoredTag>): String = Details.encodeToString(tags)

    @ColumnTypeConverter
    fun jsonToTags(json: String): List<StoredTag> = Details.decodeFromString(json)

    @ColumnTypeConverter
    fun studiosToJson(studios: List<StoredStudio>): String = Details.encodeToString(studios)

    @ColumnTypeConverter
    fun jsonToStudios(json: String): List<StoredStudio> = Details.decodeFromString(json)

    @ColumnTypeConverter
    fun linksToJson(links: List<StoredLink>): String = Details.encodeToString(links)

    @ColumnTypeConverter
    fun jsonToLinks(json: String): List<StoredLink> = Details.decodeFromString(json)
}
