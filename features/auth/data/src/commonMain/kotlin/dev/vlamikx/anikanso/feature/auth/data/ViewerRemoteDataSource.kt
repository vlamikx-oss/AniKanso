// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.auth.data

import dev.vlamikx.anikanso.core.common.Lane
import dev.vlamikx.anikanso.core.database.ViewerEntity
import dev.vlamikx.anikanso.feature.auth.domain.ViewerToken

/**
 * What the auth Feature asks AniList for. [ApolloViewerRemoteDataSource] asks it, [SampleViewerRemoteDataSource]
 * answers in the Offline sample, and [BoundViewerRemoteDataSource] picks one of them.
 */
internal interface ViewerRemoteDataSource {

    /** The Viewer the token belongs to, as the database keeps them. A failure is an `AppError`. */
    suspend fun viewer(lane: Lane = Lane.Now): Result<ViewerEntity>

    /**
     * The Viewer [candidate] belongs to, before anyone is logged in with it. `AppError.TokenRefused` when AniList doesn't
     * accept it. A failure is an `AppError`.
     */
    suspend fun viewerOf(candidate: ViewerToken, lane: Lane = Lane.Now): Result<ViewerEntity>
}
