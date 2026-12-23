// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.database

import androidx.room3.ColumnTypeConverter
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import kotlin.time.Instant

/** How the columns hold what SQLite has no type for. Room stores an enum by its name on its own. */
internal object Converters {

    @ColumnTypeConverter
    fun instantToMillis(instant: Instant?): Long? = instant?.toEpochMilliseconds()

    @ColumnTypeConverter
    fun millisToInstant(millis: Long?): Instant? = millis?.let(Instant::fromEpochMilliseconds)

    @ColumnTypeConverter
    fun stringsToJson(strings: List<String>): String = Json.encodeToString(Strings, strings)

    @ColumnTypeConverter
    fun jsonToStrings(json: String): List<String> = Json.decodeFromString(Strings, json)

    @ColumnTypeConverter
    fun scoresToJson(scores: Map<String, Double>): String = Json.encodeToString(Scores, scores)

    /** The scores keep their order. */
    @ColumnTypeConverter
    fun jsonToScores(json: String): Map<String, Double> = Json.decodeFromString(Scores, json)

    private val Strings = ListSerializer(String.serializer())
    private val Scores = MapSerializer(String.serializer(), Double.serializer())
}
