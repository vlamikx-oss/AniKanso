// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.database

import androidx.room3.Entity
import androidx.room3.ForeignKey
import kotlin.time.Instant

/**
 * A part of Media details that is only ever shown whole, kept as the JSON its Feature's `data` wrote (ADR-0065). It is
 * deleted with the media. A [StoredMediaSection] reads and writes one.
 */
@Entity(
    tableName = "media_section",
    primaryKeys = ["mediaId", "section"],
    foreignKeys = [ForeignKey(MediaEntity::class, ["id"], ["mediaId"], onDelete = ForeignKey.CASCADE)],
)
data class MediaSectionEntity(
    val mediaId: Int,
    /** Which part, such as [STATS_SECTION]. */
    val section: String,
    val json: String,
    val fetchedAt: Instant,
)

/** How AniList ranks a title, and how its users' statuses and scores of it spread. */
const val STATS_SECTION = "stats"

/** The openings and endings of an anime, from AnimeThemes.moe. */
const val THEME_SONGS_SECTION = "theme_songs"
