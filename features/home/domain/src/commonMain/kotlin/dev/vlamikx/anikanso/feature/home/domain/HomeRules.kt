// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.home.domain

import dev.vlamikx.anikanso.core.common.TimeZoneProvider
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.MediaTitle
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.progressLimit
import dev.vlamikx.anikanso.core.model.shownIn
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.daysUntil
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock
import kotlin.time.Instant

/** What Home shows of the Library. Now is by the [clock], and the days of the week are those of the [timeZone]. */
class HomeRules(private val clock: Clock, private val timeZone: TimeZoneProvider) {

    /** Continue: what the Viewer can pick up now, the last activity first. Ties go by the title they read. */
    fun continued(library: HomeLibrary): List<HomeEntry> = library.entries
        .filter { it.isInProgress && !it.isCaughtUp }
        .sortedWith(
            compareByDescending(nullsFirst<Instant>()) { entry: HomeEntry -> entry.lastActivityAt }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.media.title.shownIn(library.titleLanguage) }
                .thenBy { it.media.id },
        )

    /** The first episode to come of an anime being watched, or null when none is known. */
    fun nextEpisode(library: HomeLibrary): ComingEpisode? {
        val now = clock.now()
        return library.entries
            .filter { it.isInProgress && it.media.type == MediaType.ANIME }
            .mapNotNull { entry -> entry.media.nextAiringEpisode?.let { entry.media.title to it } }
            .filter { (_, next) -> next.airingAt > now }
            .minByOrNull { (_, next) -> next.airingAt }
            ?.let { (title, next) -> ComingEpisode(title, next.episode, next.airingAt, dayOf(next.airingAt, now)) }
    }

    private fun dayOf(airingAt: Instant, now: Instant): LocalDateTime? {
        val zone = timeZone()
        val local = airingAt.toLocalDateTime(zone)
        return local.takeIf { now.toLocalDateTime(zone).date.daysUntil(it.date) < DAYS_IN_WEEK }
    }
}

/** The [episode] of the anime called [title] that airs at [airingAt]. */
data class ComingEpisode(
    val title: MediaTitle,
    val episode: Int,
    val airingAt: Instant,
    /** The same in the Viewer's time zone. Null from a week on, when the day of the week no longer tells the day. */
    val inWeek: LocalDateTime?,
)

/** Whether it's being watched or read, for the first time or again. */
val HomeEntry.isInProgress: Boolean
    get() = status == MediaListStatus.CURRENT || status == MediaListStatus.REPEATING

private val HomeEntry.isCaughtUp: Boolean
    get() = media.progressLimit(airedEpisodes)?.let { progress >= it } == true

private val HomeEntry.lastActivityAt: Instant?
    get() = listOfNotNull(updatedAt, editedAt).maxOrNull()

private const val DAYS_IN_WEEK = 7
