// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.discover.data

import dev.vlamikx.anikanso.core.common.Lane
import dev.vlamikx.anikanso.core.database.CataloguePage
import dev.vlamikx.anikanso.feature.discover.domain.Chart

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
}
