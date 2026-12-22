// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.database

import androidx.room3.Entity
import androidx.room3.PrimaryKey
import dev.vlamikx.anikanso.core.model.AiringEpisode
import dev.vlamikx.anikanso.core.model.MediaCard
import dev.vlamikx.anikanso.core.model.MediaCover
import dev.vlamikx.anikanso.core.model.MediaFormat
import dev.vlamikx.anikanso.core.model.MediaStatus
import dev.vlamikx.anikanso.core.model.MediaTitle
import dev.vlamikx.anikanso.core.model.MediaType
import kotlin.time.Instant

/**
 * An anime or manga as lists and cards show it. Only [CatalogueDao.upsert] writes the table, always all of its columns,
 * so what a card shows never depends on which request filled it. What only one screen shows has tables of its own.
 */
@Entity(tableName = "media")
data class MediaEntity(
    @PrimaryKey val id: Int,
    val type: MediaType,
    val format: MediaFormat?,
    val status: MediaStatus?,
    val isAdult: Boolean,
    val titleRomaji: String?,
    val titleEnglish: String?,
    val titleNative: String?,
    val coverMedium: String?,
    val coverLarge: String?,
    val coverExtraLarge: String?,
    val coverColor: String?,
    val episodes: Int?,
    val chapters: Int?,
    val volumes: Int?,
    val startYear: Int?,
    val weightedScore: Int?,
    /** The number of the next episode, and [nextAiringAt] its time: both are null or neither is. */
    val nextAiringEpisode: Int?,
    val nextAiringAt: Instant?,
    /** Stored as JSON, because only the catalogue card shows them and no query filters on them. */
    val genres: List<String>,
)

fun MediaEntity.toCard(): MediaCard = MediaCard(
    id = id,
    type = type,
    format = format,
    status = status,
    isAdult = isAdult,
    title = MediaTitle(romaji = titleRomaji, english = titleEnglish, native = titleNative),
    cover = MediaCover(medium = coverMedium, large = coverLarge, extraLarge = coverExtraLarge, color = coverColor),
    episodes = episodes,
    chapters = chapters,
    volumes = volumes,
    startYear = startYear,
    weightedScore = weightedScore,
    genres = genres,
    nextAiringEpisode = nextAiringEpisode?.let { episode -> nextAiringAt?.let { AiringEpisode(episode, it) } },
)

internal fun MediaCard.toEntity(): MediaEntity = MediaEntity(
    id = id,
    type = type,
    format = format,
    status = status,
    isAdult = isAdult,
    titleRomaji = title.romaji,
    titleEnglish = title.english,
    titleNative = title.native,
    coverMedium = cover.medium,
    coverLarge = cover.large,
    coverExtraLarge = cover.extraLarge,
    coverColor = cover.color,
    episodes = episodes,
    chapters = chapters,
    volumes = volumes,
    startYear = startYear,
    weightedScore = weightedScore,
    nextAiringEpisode = nextAiringEpisode?.episode,
    nextAiringAt = nextAiringEpisode?.airingAt,
    genres = genres,
)
