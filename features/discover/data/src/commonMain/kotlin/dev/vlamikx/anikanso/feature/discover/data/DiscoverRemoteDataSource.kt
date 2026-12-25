// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.discover.data

import dev.vlamikx.anikanso.core.common.Lane
import dev.vlamikx.anikanso.core.database.CataloguePage
import dev.vlamikx.anikanso.core.model.Chart
import dev.vlamikx.anikanso.core.model.MediaFormat
import dev.vlamikx.anikanso.core.model.PersonKind
import dev.vlamikx.anikanso.core.model.Season

/**
 * What the discover Feature asks AniList for. [ApolloDiscoverRemoteDataSource] asks it,
 * [SampleDiscoverRemoteDataSource] answers in the Offline sample, and [BoundDiscoverRemoteDataSource] picks one
 * of them.
 *
 * Every method takes the lane of its request, because only the caller knows whether someone waits for the answer.
 */
internal interface DiscoverRemoteDataSource {

    /**
     * Page [page] of [chart], counted from 1. Without [showAdult] it has no adult media. A failure is an `AppError`.
     */
    suspend fun chart(chart: Chart, page: Int, showAdult: Boolean, lane: Lane = Lane.Now): Result<CataloguePage>

    /** Page [page] of the anime of [season] in [SeasonFormats], the most popular first. The rest is as for [chart]. */
    suspend fun season(season: Season, page: Int, showAdult: Boolean, lane: Lane = Lane.Now): Result<CataloguePage>

    /** Page [page] of the media that [search] finds. The rest is as for [chart]. */
    suspend fun searchMedia(
        search: MediaSearch,
        page: Int,
        showAdult: Boolean,
        lane: Lane = Lane.Now,
    ): Result<CataloguePage>

    /** Page [page] of the characters, staff or studios that match [query], the best match first. */
    suspend fun searchPeople(kind: PersonKind, query: String, page: Int, lane: Lane = Lane.Now): Result<CataloguePage>

    /** The names of every genre, the adult one too. */
    suspend fun genres(lane: Lane = Lane.Now): Result<List<String>>

    /** Every tag, the adult ones too. */
    suspend fun tags(lane: Lane = Lane.Now): Result<List<StoredTag>>
}

/** The formats a Season is made of: every one an anime has but music videos. */
internal val SeasonFormats = listOf(
    MediaFormat.TV,
    MediaFormat.TV_SHORT,
    MediaFormat.MOVIE,
    MediaFormat.OVA,
    MediaFormat.ONA,
    MediaFormat.SPECIAL,
)
