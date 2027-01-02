// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.notifications.data

import dev.vlamikx.anikanso.core.common.Lane
import dev.vlamikx.anikanso.core.database.NotificationEntity
import dev.vlamikx.anikanso.core.model.MediaCard
import dev.vlamikx.anikanso.core.model.PersonCard

/**
 * What the notifications Feature asks AniList for. [ApolloNotificationsRemoteDataSource] asks it,
 * [SampleNotificationsRemoteDataSource] answers in the Offline sample, and [BoundNotificationsRemoteDataSource] picks
 * one of them.
 */
internal interface NotificationsRemoteDataSource {

    /**
     * The [page] of the Inbox of the Viewer the token belongs to, counted from 1, the newest item first. A page has 50
     * items, and no way to ask for another number. A failure is an `AppError`.
     */
    suspend fun inbox(page: Int, lane: Lane = Lane.Now): Result<InboxPage>
}

/** One page of the Inbox. */
internal data class InboxPage(val items: List<FetchedInboxItem>, val hasNext: Boolean)

/** An [item] of the Inbox, and the card of what it is about if AniList gave one. */
internal data class FetchedInboxItem(
    val item: NotificationEntity,
    val media: MediaCard? = null,
    val person: PersonCard? = null,
)
