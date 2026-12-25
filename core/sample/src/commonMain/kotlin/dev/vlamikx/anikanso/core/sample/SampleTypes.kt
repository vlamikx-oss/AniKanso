// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.sample

import dev.vlamikx.anikanso.core.model.AiringEpisode
import dev.vlamikx.anikanso.core.model.MediaCard
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.ScoreFormat
import dev.vlamikx.anikanso.core.model.Season
import dev.vlamikx.anikanso.core.model.StaffNameLanguage
import dev.vlamikx.anikanso.core.model.TitleLanguage
import kotlinx.datetime.LocalDate
import kotlin.time.Instant

/** An invented anime or manga: its [card], and what Discover's Charts and search sort and filter by. */
data class SampleMedia(
    val card: MediaCard,
    /** The Season an anime starts in. A manga has none. */
    val season: Season?,
    /** Where it comes from, as AniList's two-letter code: `JP`, or `KR` for a manhwa. */
    val country: String,
    /** Some of AniList's tags that suit its genres. */
    val tags: List<String>,
    /** In how many Libraries it is. */
    val popularity: Int,
    /** How much it is talked about now. */
    val trending: Int,
)

/** One of AniList's tags that the sample's titles have, in its [category]. */
data class SampleTag(val name: String, val category: String, val isAdult: Boolean = false)

/** One episode of the anime [mediaId], aired or coming. */
data class SampleAiring(val mediaId: Int, val episode: AiringEpisode)

/** The Viewer the Offline sample starts logged in as. */
data class SampleViewer(
    val id: Int,
    val name: String,
    val titleLanguage: TitleLanguage,
    val staffNameLanguage: StaffNameLanguage,
    val scoreFormat: ScoreFormat,
    val displayAdultContent: Boolean,
    /** The names of the anime Custom lists, in the Viewer's order. There is no manga one. */
    val animeCustomLists: List<String>,
)

/** The Library entry [id] of the sample Viewer. */
data class SampleLibraryEntry(
    val id: Int,
    val mediaId: Int,
    val status: MediaListStatus,
    /** The episodes watched or the chapters read. */
    val progress: Int,
    /** Out of 100, whatever the Viewer's Score format. 0 is unscored. */
    val scoreRaw: Int,
    /** How often it was watched or read again. */
    val rewatches: Int,
    /** The Custom lists it is in, by name. */
    val customLists: Set<String>,
    val startedOn: LocalDate?,
    val completedOn: LocalDate?,
    val createdAt: Instant,
    val updatedAt: Instant,
)
