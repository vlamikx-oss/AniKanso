// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.media.data

import dev.vlamikx.anikanso.core.common.Lane
import dev.vlamikx.anikanso.core.database.StoredLink
import dev.vlamikx.anikanso.core.database.StoredStudio
import dev.vlamikx.anikanso.core.database.StoredTag
import dev.vlamikx.anikanso.core.model.CharacterRole
import dev.vlamikx.anikanso.core.model.MediaCard
import dev.vlamikx.anikanso.core.model.MediaRelation
import dev.vlamikx.anikanso.core.model.MediaSeason
import dev.vlamikx.anikanso.core.model.MediaSource
import dev.vlamikx.anikanso.core.model.PersonCard
import dev.vlamikx.anikanso.core.model.VoiceActorLanguage

/**
 * What the media Feature asks AniList for, and AnimeThemes.moe for the Theme songs. [ApolloMediaRemoteDataSource] asks it,
 * [SampleMediaRemoteDataSource] answers in the Offline sample, and [BoundMediaRemoteDataSource] picks one
 * of them.
 *
 * Every method that asks AniList takes the lane of its request, because only the caller knows whether someone waits for
 * the answer.
 */
internal interface MediaRemoteDataSource {

    /** The top of the page of the media [mediaId], adult or not. A failure is an `AppError`. */
    suspend fun top(mediaId: Int, lane: Lane = Lane.Now): Result<FetchedTop>

    /**
     * What the page of the media [mediaId] shows further down, with voice actors who speak [voiceActors]. A failure is an
     * `AppError`.
     */
    suspend fun sections(mediaId: Int, voiceActors: VoiceActorLanguage, lane: Lane = Lane.Now): Result<FetchedSections>

    /** A page of the characters alone, counted from 1, sorted as in [sections]. So are the other lists. */
    suspend fun characters(
        mediaId: Int,
        voiceActors: VoiceActorLanguage,
        page: Int,
        lane: Lane = Lane.Now,
    ): Result<FetchedPage<FetchedCharacter>>

    suspend fun staff(mediaId: Int, page: Int, lane: Lane = Lane.Now): Result<FetchedPage<FetchedStaff>>

    /** All of them on one page, in no order. */
    suspend fun relations(mediaId: Int, lane: Lane = Lane.Now): Result<FetchedPage<FetchedRelation>>

    suspend fun recommendations(
        mediaId: Int,
        page: Int,
        lane: Lane = Lane.Now,
    ): Result<FetchedPage<FetchedRecommendation>>

    /**
     * The openings and endings of the anime that AniList knows as [mediaId], from AnimeThemes.moe. None when it doesn't
     * know the anime. A failure is an `AppError`.
     */
    suspend fun themeSongs(mediaId: Int): Result<StoredThemeSongs>
}

/** The top of a media's page: its [card], and the rest that `media_detail` keeps. Null is what AniList doesn't know. */
internal data class FetchedTop(
    val card: MediaCard,
    val synonyms: List<String> = emptyList(),
    val bannerImage: String? = null,
    /** The synopsis, in AniList's HTML. */
    val description: String? = null,
    val startDate: FetchedDate = FetchedDate(),
    val endDate: FetchedDate = FetchedDate(),
    val season: MediaSeason? = null,
    val seasonYear: Int? = null,
    val duration: Int? = null,
    val source: MediaSource? = null,
    val meanScore: Int? = null,
    val popularity: Int? = null,
    val favourites: Int? = null,
    val isFavouriteBlocked: Boolean = false,
    val trailer: FetchedTrailer? = null,
    val tags: List<StoredTag> = emptyList(),
    val studios: List<StoredStudio> = emptyList(),
    val externalLinks: List<StoredLink> = emptyList(),
)

/** A day of which any part may be unknown. */
internal data class FetchedDate(val year: Int? = null, val month: Int? = null, val day: Int? = null)

/** The trailer [id] on [site], such as "youtube". */
internal data class FetchedTrailer(val id: String, val site: String, val thumbnail: String?)

/** The first page of each list of a media, in AniList's order, but all of its relations, in no order, and its stats. */
internal data class FetchedSections(
    val characters: FetchedPage<FetchedCharacter>,
    val staff: FetchedPage<FetchedStaff>,
    val relations: List<FetchedRelation>,
    val recommendations: FetchedPage<FetchedRecommendation>,
    val stats: StoredStats,
)

/** The [owner] is the media whose list it is. A page that was asked for alone has it, those of [FetchedSections] don't. */
internal data class FetchedPage<T>(val items: List<T>, val hasNextPage: Boolean, val owner: MediaCard? = null)

/** A character, and one of the voice actors who speak them in the language asked for. */
internal data class FetchedCharacter(val card: PersonCard, val role: CharacterRole?, val voiceActor: PersonCard?)

/** Someone who worked on a media, and as what. Someone with two roles is there twice. */
internal data class FetchedStaff(val card: PersonCard, val role: String?)

internal data class FetchedRelation(val card: MediaCard, val relation: MediaRelation, val startDate: FetchedDate)

/** A media that AniList's users recommend, with the balance of their votes. */
internal data class FetchedRecommendation(val card: MediaCard, val rating: Int)
