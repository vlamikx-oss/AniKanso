// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.notifications.data

import dev.vlamikx.anikanso.core.database.NotificationEntity
import dev.vlamikx.anikanso.core.model.InboxItemType
import dev.vlamikx.anikanso.core.model.PersonCard
import dev.vlamikx.anikanso.core.network.graphql.fragment.MediaCardFields
import dev.vlamikx.anikanso.core.network.toMediaCard
import dev.vlamikx.anikanso.core.network.toPersonCard
import dev.vlamikx.anikanso.feature.notifications.data.graphql.InboxPageQuery
import kotlin.time.Instant

/**
 * The page, or null for an answer that doesn't say what is on it or whether there is another: that would be taken for
 * the end of the Inbox, and the stored items would go.
 */
internal fun InboxPageQuery.Page.toInboxPage(): InboxPage? {
    val hasNext = pageInfo?.hasNextPage ?: return null
    val all = notifications ?: return null
    return InboxPage(
        items = all.mapNotNull { it?.toItem() },
        // A page with nothing on it is the last one, whatever AniList says.
        hasNext = hasNext && all.isNotEmpty(),
    )
}

/** The item, or null for one of another type or without a time, which has no place in the list. */
private fun InboxPageQuery.Notification.toItem(): FetchedInboxItem? = aboutATitle() ?: aboutASubmission()

private fun InboxPageQuery.Notification.aboutATitle(): FetchedInboxItem? = onAiringNotification?.run {
    fetched(id, InboxItemType.AIRING, createdAt, media?.mediaCardFields) {
        copy(mediaId = animeId, episode = this@run.episode)
    }
} ?: onRelatedMediaAdditionNotification?.run {
    fetched(id, InboxItemType.RELATED_MEDIA_ADDITION, createdAt, media?.mediaCardFields) {
        copy(mediaId = this@run.mediaId)
    }
} ?: onMediaDataChangeNotification?.run {
    fetched(id, InboxItemType.MEDIA_DATA_CHANGE, createdAt, media?.mediaCardFields) {
        copy(mediaId = this@run.mediaId, reason = this@run.reason)
    }
} ?: onMediaMergeNotification?.run {
    fetched(id, InboxItemType.MEDIA_MERGE, createdAt, media?.mediaCardFields) {
        copy(
            mediaId = this@run.mediaId,
            reason = this@run.reason,
            deletedTitles = deletedMediaTitles.orEmpty().filterNotNull(),
        )
    }
} ?: onMediaDeletionNotification?.run {
    fetched(id, InboxItemType.MEDIA_DELETION, createdAt) {
        copy(reason = this@run.reason, deletedTitles = listOfNotNull(deletedMediaTitle))
    }
}

private fun InboxPageQuery.Notification.aboutASubmission(): FetchedInboxItem? =
    onMediaSubmissionUpdateNotification?.run {
        fetched(id, InboxItemType.MEDIA_SUBMISSION_UPDATE, createdAt, media?.mediaCardFields) {
            copy(
                mediaId = media?.mediaCardFields?.id,
                submissionStatus = status,
                notes = this@run.notes,
                submittedTitle = this@run.submittedTitle,
            )
        }
    } ?: onStaffSubmissionUpdateNotification?.run {
        val card = staff?.staffCardFields?.toPersonCard()
        fetched(id, InboxItemType.STAFF_SUBMISSION_UPDATE, createdAt, person = card) {
            copy(staffId = card?.id, submissionStatus = status, notes = this@run.notes)
        }
    } ?: onCharacterSubmissionUpdateNotification?.run {
        val card = character?.characterCardFields?.toPersonCard()
        fetched(id, InboxItemType.CHARACTER_SUBMISSION_UPDATE, createdAt, person = card) {
            copy(characterId = card?.id, submissionStatus = status, notes = this@run.notes)
        }
    }

/** The item with what every type has, to which [fill] adds the rest. */
private inline fun fetched(
    id: Int,
    type: InboxItemType,
    createdAt: Int?,
    media: MediaCardFields? = null,
    person: PersonCard? = null,
    fill: NotificationEntity.() -> NotificationEntity,
): FetchedInboxItem? = createdAt?.let {
    val item = NotificationEntity(id, type, Instant.fromEpochSeconds(it.toLong()))
    FetchedInboxItem(item.fill(), media?.toMediaCard(), person)
}
