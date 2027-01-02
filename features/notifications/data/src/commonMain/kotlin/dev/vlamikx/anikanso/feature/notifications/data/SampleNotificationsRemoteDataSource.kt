// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.notifications.data

import dev.vlamikx.anikanso.core.common.Lane
import dev.vlamikx.anikanso.core.database.NotificationEntity
import dev.vlamikx.anikanso.core.model.InboxItemType
import dev.vlamikx.anikanso.core.model.MediaStatus
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.sample.SampleData
import dev.zacsweers.metro.Inject
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours

/** Answers with one item of each type, at once and always (ADR-0070). Their times count back from when it started. */
@Inject
internal class SampleNotificationsRemoteDataSource(private val sample: SampleData) : NotificationsRemoteDataSource {

    override suspend fun inbox(page: Int, lane: Lane): Result<InboxPage> =
        Result.success(InboxPage(items = if (page == 1) items() else emptyList(), hasNext = false))

    private fun items(): List<FetchedInboxItem> {
        val anime = sample.media.filter { it.card.type == MediaType.ANIME && !it.card.isAdult }.map { it.card }
        val manga = sample.media.first { it.card.type == MediaType.MANGA && !it.card.isAdult }.card
        val upcoming = anime.first { it.status == MediaStatus.NOT_YET_RELEASED }
        val finished = anime.filter { it.status == MediaStatus.FINISHED }
        val titles = anime.associateBy { it.id }
        val aired = sample.airingSchedule.last { it.episode.airingAt <= sample.startedAt && it.mediaId in titles }
        val staff = sample.staff.first()
        val character = sample.characters.first()
        return listOf(
            FetchedInboxItem(
                item(InboxItemType.AIRING, sample.startedAt - aired.episode.airingAt)
                    .copy(mediaId = aired.mediaId, episode = aired.episode.episode),
                media = titles[aired.mediaId],
            ),
            FetchedInboxItem(
                item(InboxItemType.RELATED_MEDIA_ADDITION, 5.hours).copy(mediaId = upcoming.id),
                media = upcoming,
            ),
            FetchedInboxItem(
                item(InboxItemType.MEDIA_DATA_CHANGE, 20.hours)
                    .copy(mediaId = manga.id, reason = "The chapters are now counted as in the collected volumes."),
                media = manga,
            ),
            FetchedInboxItem(
                item(InboxItemType.MEDIA_SUBMISSION_UPDATE, 2.days)
                    .copy(mediaId = finished[0].id, submissionStatus = "ACCEPTED"),
                media = finished[0],
            ),
            FetchedInboxItem(
                item(InboxItemType.STAFF_SUBMISSION_UPDATE, 3.days)
                    .copy(
                        staffId = staff.id,
                        submissionStatus = "PARTIALLY_ACCEPTED",
                        notes = "No source for the age.",
                    ),
                person = staff,
            ),
            FetchedInboxItem(
                item(InboxItemType.CHARACTER_SUBMISSION_UPDATE, 6.days)
                    .copy(characterId = character.id, submissionStatus = "REJECTED", notes = "This is a spoiler."),
                person = character,
            ),
            FetchedInboxItem(
                item(InboxItemType.MEDIA_MERGE, 12.days).copy(
                    mediaId = finished[1].id,
                    reason = "The second half isn't a season of its own.",
                    deletedTitles = listOf("${finished[1].title.romaji} Part 2"),
                ),
                media = finished[1],
            ),
            FetchedInboxItem(
                item(InboxItemType.MEDIA_DELETION, 30.days)
                    .copy(reason = "It was never released.", deletedTitles = listOf("The Lighthouse That Wasn't")),
            ),
        ).newestFirst()
    }

    private fun item(type: InboxItemType, ago: Duration) =
        NotificationEntity(id = 0, type, createdAt = sample.startedAt - ago)

    /** In the order of their times, with ids that follow it, as AniList's do. */
    private fun List<FetchedInboxItem>.newestFirst() = sortedByDescending { it.item.createdAt }
        .mapIndexed { place, fetched ->
            fetched.copy(item = fetched.item.copy(id = SampleData.FIRST_ID + size - place))
        }
}
