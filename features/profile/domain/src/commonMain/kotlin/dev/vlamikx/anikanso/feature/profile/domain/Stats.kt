// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.profile.domain

import dev.vlamikx.anikanso.core.model.MediaFormat
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.ScoreFormat
import kotlinx.serialization.Serializable

/**
 * The Viewer's Stats, as AniList counts them. They are stored as JSON, and fetched again when a change of these
 * classes makes it unreadable.
 */
@Serializable
data class Stats(
    /** The Viewer's Score format when AniList counted them, on whose scale the buckets of the scores are. */
    val scoreFormat: ScoreFormat,
    val anime: TypeStats,
    val manga: TypeStats,
)

/** The Stats of one type. The means are raw, 0 to 100, and 0 where nothing is scored. */
@Serializable
data class TypeStats(
    /** The titles in the Library, without the planned ones. */
    val titles: Int,
    val meanScore: Double,
    val standardDeviation: Double,
    val minutesWatched: Int,
    val episodesWatched: Int,
    val chaptersRead: Int,
    val volumesRead: Int,
    /** By score, on the scale of [Stats.scoreFormat]: see [scoreOfBucket]. */
    val scores: List<StatsGroup<Int>>,
    /** By the number of episodes or chapters, such as "7-16". */
    val lengths: List<StatsGroup<String>>,
    val statuses: List<StatsGroup<MediaListStatus>>,
    val formats: List<StatsGroup<MediaFormat>>,
    /** By country, as a two-letter code. */
    val countries: List<StatsGroup<String>>,
    val releaseYears: List<StatsGroup<Int>>,
    /** By the year the Viewer began them. */
    val startYears: List<StatsGroup<Int>>,
    val genres: List<StatsGroup<String>>,
    val tags: List<StatsGroup<StatsTag>>,
    val staff: List<StatsGroup<StatsPerson>>,
    /** Of anime alone. */
    val voiceActors: List<StatsGroup<StatsPerson>>,
    /** Of anime alone. */
    val studios: List<StatsGroup<StatsStudio>>,
)

/** The titles that share [key], in no order. */
@Serializable
data class StatsGroup<out Key>(
    val key: Key,
    val titles: Int,
    val meanScore: Double,
    /** The minutes watched of anime, or the chapters read of manga. */
    val amount: Int,
)

@Serializable
data class StatsTag(val id: Int, val name: String, val isAdult: Boolean)

/** Someone of the staff, named as the Viewer had chosen on AniList when the Stats were fetched. */
@Serializable
data class StatsPerson(val id: Int, val name: String, val image: String?)

@Serializable
data class StatsStudio(val id: Int, val name: String)
