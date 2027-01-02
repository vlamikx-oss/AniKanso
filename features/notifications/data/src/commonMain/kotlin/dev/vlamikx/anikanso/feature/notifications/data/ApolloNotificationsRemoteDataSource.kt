// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.notifications.data

import com.apollographql.apollo.ApolloClient
import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.common.Lane
import dev.vlamikx.anikanso.core.network.asViewer
import dev.vlamikx.anikanso.core.network.executeForData
import dev.vlamikx.anikanso.core.network.inLane
import dev.vlamikx.anikanso.feature.notifications.data.graphql.InboxPageQuery
import dev.zacsweers.metro.Inject

/** Asks AniList, with the operations in `src/commonMain/graphql`. */
@Inject
internal class ApolloNotificationsRemoteDataSource(private val client: ApolloClient) : NotificationsRemoteDataSource {

    override suspend fun inbox(page: Int, lane: Lane): Result<InboxPage> =
        client.query(InboxPageQuery(page)).inLane(lane).asViewer().executeForData().fold(
            onSuccess = { data ->
                data.Page?.toInboxPage()?.let { Result.success(it) } ?: Result.failure(AppError.NotFound())
            },
            onFailure = { Result.failure(it) },
        )
}
