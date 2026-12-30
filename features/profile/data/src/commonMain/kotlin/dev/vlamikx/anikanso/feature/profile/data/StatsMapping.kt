// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.profile.data

import dev.vlamikx.anikanso.core.model.MediaFormat
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.ScoreFormat
import dev.vlamikx.anikanso.feature.profile.data.graphql.ViewerStatsQuery
import dev.vlamikx.anikanso.feature.profile.domain.Stats
import dev.vlamikx.anikanso.feature.profile.domain.StatsGroup
import dev.vlamikx.anikanso.feature.profile.domain.StatsPerson
import dev.vlamikx.anikanso.feature.profile.domain.StatsStudio
import dev.vlamikx.anikanso.feature.profile.domain.StatsTag
import dev.vlamikx.anikanso.feature.profile.domain.TypeStats

// AniList's Stats as the domain's. Apollo makes a class for each list of each type, so each is mapped on its own.

/** The Stats, or null when AniList leaves out those of a type. */
internal fun ViewerStatsQuery.Viewer.toViewerStats(): ViewerStats? {
    val anime = statistics?.anime ?: return null
    val manga = statistics.manga ?: return null
    // AniList's own default, as for the Viewer's row.
    val scoreFormat = enumOrNull<ScoreFormat>(mediaListOptions?.scoreFormat) ?: ScoreFormat.POINT_10
    return ViewerStats(id, Stats(scoreFormat, anime.toTypeStats(), manga.toTypeStats()))
}

private fun ViewerStatsQuery.Anime.toTypeStats() = TypeStats(
    titles = count,
    meanScore = meanScore,
    standardDeviation = standardDeviation,
    minutesWatched = minutesWatched,
    episodesWatched = episodesWatched,
    chaptersRead = chaptersRead,
    volumesRead = volumesRead,
    scores = scores.groups { group(it.score, it.count, it.meanScore, it.minutesWatched) },
    lengths = lengths.groups { group(it.length, it.count, it.meanScore, it.minutesWatched) },
    statuses = statuses.groups {
        group(enumOrNull<MediaListStatus>(it.status), it.count, it.meanScore, it.minutesWatched)
    },
    formats = formats.groups { group(enumOrNull<MediaFormat>(it.format), it.count, it.meanScore, it.minutesWatched) },
    countries = countries.groups { group(it.country?.toString(), it.count, it.meanScore, it.minutesWatched) },
    releaseYears = releaseYears.groups { group(it.releaseYear, it.count, it.meanScore, it.minutesWatched) },
    startYears = startYears.groups { group(it.startYear, it.count, it.meanScore, it.minutesWatched) },
    genres = genres.groups { group(it.genre, it.count, it.meanScore, it.minutesWatched) },
    tags = tags.groups {
        group(it.tag?.run { StatsTag(id, name, isAdult ?: false) }, it.count, it.meanScore, it.minutesWatched)
    },
    staff = staff.groups {
        group(
            it.staff?.run {
                person(id, name?.userPreferred, image?.medium)
            },
            it.count,
            it.meanScore,
            it.minutesWatched,
        )
    },
    voiceActors = voiceActors.groups {
        group(
            it.voiceActor?.run {
                person(id, name?.userPreferred, image?.medium)
            },
            it.count,
            it.meanScore,
            it.minutesWatched,
        )
    },
    studios = studios.groups {
        group(it.studio?.run { StatsStudio(id, name) }, it.count, it.meanScore, it.minutesWatched)
    },
)

private fun ViewerStatsQuery.Manga.toTypeStats() = TypeStats(
    titles = count,
    meanScore = meanScore,
    standardDeviation = standardDeviation,
    minutesWatched = minutesWatched,
    episodesWatched = episodesWatched,
    chaptersRead = chaptersRead,
    volumesRead = volumesRead,
    scores = scores.groups { group(it.score, it.count, it.meanScore, it.chaptersRead) },
    lengths = lengths.groups { group(it.length, it.count, it.meanScore, it.chaptersRead) },
    statuses = statuses.groups {
        group(enumOrNull<MediaListStatus>(it.status), it.count, it.meanScore, it.chaptersRead)
    },
    formats = formats.groups { group(enumOrNull<MediaFormat>(it.format), it.count, it.meanScore, it.chaptersRead) },
    countries = countries.groups { group(it.country?.toString(), it.count, it.meanScore, it.chaptersRead) },
    releaseYears = releaseYears.groups { group(it.releaseYear, it.count, it.meanScore, it.chaptersRead) },
    startYears = startYears.groups { group(it.startYear, it.count, it.meanScore, it.chaptersRead) },
    genres = genres.groups { group(it.genre, it.count, it.meanScore, it.chaptersRead) },
    tags = tags.groups {
        group(it.tag?.run { StatsTag(id, name, isAdult ?: false) }, it.count, it.meanScore, it.chaptersRead)
    },
    staff = staff.groups {
        group(it.staff?.run { person(id, name?.userPreferred, image?.medium) }, it.count, it.meanScore, it.chaptersRead)
    },
    voiceActors = emptyList(),
    studios = emptyList(),
)

/** The groups of a list, without the ones AniList leaves out or gives no key the app knows. */
private inline fun <Group : Any, Key : Any> List<Group?>?.groups(
    transform: (Group) -> StatsGroup<Key>?,
): List<StatsGroup<Key>> = orEmpty().mapNotNull { group -> group?.let(transform) }

private fun <Key : Any> group(key: Key?, titles: Int, meanScore: Double, amount: Int): StatsGroup<Key>? =
    key?.let { StatsGroup(it, titles, meanScore, amount) }

private fun person(id: Int, name: String?, image: String?): StatsPerson? = name?.let { StatsPerson(id, it, image) }

/** The value of [E] with the same name as Apollo's enum value, or null when [E] has none. */
private inline fun <reified E : Enum<E>> enumOrNull(remote: Enum<*>?): E? =
    enumValues<E>().find { it.name == remote?.name }
