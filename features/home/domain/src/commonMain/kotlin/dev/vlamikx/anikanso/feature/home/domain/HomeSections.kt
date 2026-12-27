// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.home.domain

import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.isAiringAnime
import dev.vlamikx.anikanso.core.model.isInProgress
import dev.vlamikx.anikanso.core.model.progressLimit
import dev.vlamikx.anikanso.core.model.shownIn
import kotlin.time.Instant

/** The sections of Home, in their order. Each entry being watched or read is in one at most. */
enum class HomeSection(val type: MediaType) {
    /** The anime to go on with, but for the ones in [NewEpisodes]. */
    ContinueWatching(MediaType.ANIME),

    /** The airing anime with aired episodes still to watch. */
    NewEpisodes(MediaType.ANIME),

    /** The airing anime that are Caught up, which wait for their next episode. */
    Airing(MediaType.ANIME),

    /** The manga to go on with, light novels among them. */
    ContinueReading(MediaType.MANGA),
}

/**
 * What the Viewer can pick up now and what they wait for, without the sections that have nothing. The last activity
 * comes first, but in [HomeSection.Airing] the next episode does. Ties go by the title they read.
 */
fun HomeLibrary.sections(): Map<HomeSection, List<HomeEntry>> {
    val byTitle = compareBy(String.CASE_INSENSITIVE_ORDER) { entry: HomeEntry ->
        entry.media.title.shownIn(titleLanguage)
    }
        .thenBy { it.media.id }
    val bySection = entries.groupBy { it.section }
    return HomeSection.entries.mapNotNull { section ->
        val order = if (section == HomeSection.Airing) NextEpisodeFirst else LastActivityFirst
        bySection[section]?.let { section to it.sortedWith(order.then(byTitle)) }
    }.toMap()
}

private val LastActivityFirst = compareByDescending(nullsFirst<Instant>()) { entry: HomeEntry ->
    listOfNotNull(entry.updatedAt, entry.editedAt).maxOrNull()
}

private val NextEpisodeFirst = compareBy(nullsLast<Instant>()) { entry: HomeEntry ->
    entry.media.nextAiringEpisode?.airingAt
}

/** Null when there is nothing to go on with or to wait for. */
private val HomeEntry.section: HomeSection?
    get() = when {
        !status.isInProgress -> null
        isCaughtUp -> HomeSection.Airing.takeIf { media.isAiringAnime }
        media.type == MediaType.MANGA -> HomeSection.ContinueReading
        media.isAiringAnime && airedEpisodes != null -> HomeSection.NewEpisodes
        else -> HomeSection.ContinueWatching
    }

private val HomeEntry.isCaughtUp: Boolean
    get() = media.progressLimit(airedEpisodes)?.let { progress >= it } == true
