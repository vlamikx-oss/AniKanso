// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.sample

import dev.vlamikx.anikanso.core.model.AiringEpisode
import dev.vlamikx.anikanso.core.model.MediaCard
import dev.vlamikx.anikanso.core.model.MediaCover
import dev.vlamikx.anikanso.core.model.MediaSeason
import dev.vlamikx.anikanso.core.model.MediaStatus
import dev.vlamikx.anikanso.core.model.MediaTitle
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.Season
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant

/**
 * The titles as media. A title's numbers, such as its score, come from its place in the list, so they look mixed but
 * stay the same from one start to the next.
 */
internal class SampleCatalogue(private val calendar: SampleCalendar) {

    val airingAnime: List<SampleMedia> = AiringAnime.mapIndexed { index, title ->
        anime(
            title = title,
            place = index,
            status = MediaStatus.RELEASING,
            season = calendar.season,
            next = AiringEpisode(episode = airedEpisodes(index) + 1, airingAt = nextAiring(index)),
        )
    }

    val upcomingAnime: List<SampleMedia> = UpcomingAnime.mapIndexed { index, title ->
        anime(
            title = title,
            place = AiringAnime.size + index,
            status = MediaStatus.NOT_YET_RELEASED,
            season = calendar.season.next(),
        )
    }

    val finishedAnime: List<SampleMedia> = FinishedAnime.mapIndexed { index, title ->
        anime(
            title = title,
            place = AiringAnime.size + UpcomingAnime.size + index,
            status = MediaStatus.FINISHED,
            season = Season(
                season = MediaSeason.entries[index % MediaSeason.entries.size],
                year = calendar.year - 1 - index % YEARS_BACK,
            ),
        )
    }

    val anime: List<SampleMedia> = airingAnime + upcomingAnime + finishedAnime

    val manga: List<SampleMedia> = JapaneseManga.mapIndexed { index, title -> manga(title, index, country = "JP") } +
        KoreanManga.mapIndexed { index, title -> manga(title, JapaneseManga.size + index, country = "KR") }

    /** The [NEAR_EPISODES] episodes on each side of now, of every airing anime. */
    val airingSchedule: List<SampleAiring> = airingAnime.flatMap { media ->
        val next = checkNotNull(media.card.nextAiringEpisode)
        val last = media.card.episodes ?: Int.MAX_VALUE
        (next.episode - NEAR_EPISODES..<next.episode + NEAR_EPISODES).filter { it in 1..last }.map { episode ->
            SampleAiring(media.card.id, AiringEpisode(episode, next.airingAt + WEEK * (episode - next.episode)))
        }
    }.sortedBy { it.episode.airingAt }

    private fun airedEpisodes(index: Int) = 2 + spread(index, step = 5, size = 8)

    /** An episode earlier today is out, so what comes next is a week later. */
    private fun nextAiring(index: Int): Instant {
        val later = index - EarlierToday.size
        val onOtherDays = later - LaterToday.size
        return when {
            later < 0 -> calendar.earlierToday(EarlierToday[index]) + WEEK
            onOtherDays < 0 -> calendar.laterToday(LaterToday[later])
            else -> calendar.onDay(days = 1 + onOtherDays % OTHER_DAYS, hour = 9 + spread(index, step = 5, size = 14))
        }
    }

    private fun anime(
        title: SampleTitle,
        place: Int,
        status: MediaStatus,
        season: Season,
        next: AiringEpisode? = null,
    ) = SampleMedia(
        card = card(title, MediaType.ANIME, id = SampleData.FIRST_ID + place, status, startYear = season.year)
            .copy(episodes = title.length, nextAiringEpisode = next),
        season = season,
        country = "JP",
        tags = tags(title, place),
        popularity = popularity(place),
        // What airs now is talked about most.
        trending = trending(place) + if (status == MediaStatus.RELEASING) AIRING_TREND else 0,
    )

    private fun manga(title: SampleTitle, place: Int, country: String) = SampleMedia(
        card = card(
            title = title,
            type = MediaType.MANGA,
            id = SampleData.FIRST_ID + FIRST_MANGA + place,
            status = if (title.length == null) MediaStatus.RELEASING else MediaStatus.FINISHED,
            startYear = calendar.year - 1 - place % YEARS_BACK,
        ).copy(chapters = title.length, volumes = title.volumes),
        season = null,
        country = country,
        tags = tags(title, place),
        popularity = popularity(place),
        trending = trending(place),
    )

    private fun card(title: SampleTitle, type: MediaType, id: Int, status: MediaStatus, startYear: Int) = MediaCard(
        id = id,
        type = type,
        format = title.format,
        status = status,
        isAdult = title.isAdult,
        title = MediaTitle(romaji = title.romaji, english = title.english, native = title.native),
        cover = MediaCover(medium = null, large = null, extraLarge = null, color = CoverColors[id % CoverColors.size]),
        episodes = null,
        chapters = null,
        volumes = null,
        startYear = startYear,
        weightedScore = score(id - SampleData.FIRST_ID).takeUnless { status == MediaStatus.NOT_YET_RELEASED },
        genres = title.genreNames,
        nextAiringEpisode = null,
    )

    private fun tags(title: SampleTitle, place: Int) =
        title.genreNames.mapNotNull { TagOfGenre[it] } + Protagonists[place % Protagonists.size]

    private fun score(place: Int) = LOWEST_SCORE + spread(place, step = 17, size = 41)

    private fun popularity(place: Int) = SMALLEST_FOLLOWING * (1 + spread(place, step = 59, size = 211))

    private fun trending(place: Int) = 1 + spread(place, step = 83, size = 211)
}

/**
 * Mixes the places of a list: neighbours land [step] apart below [size]. When [step] and [size] share no factor, [size]
 * places in a row give [size] different numbers.
 */
internal fun spread(place: Int, step: Int, size: Int): Int = place * step % size

/** Where in the day, before and after now, the first airing anime have today's episode. */
private val EarlierToday = listOf(0.35, 0.8)
private val LaterToday = listOf(0.2, 0.5, 0.85)

/** The days of the week that aren't today. */
private const val OTHER_DAYS = 6

private const val NEAR_EPISODES = 3

private val WEEK = 7.days

private const val YEARS_BACK = 14

private const val LOWEST_SCORE = 52
private const val SMALLEST_FOLLOWING = 1_300

/** Lifts every airing anime over the rest. */
private const val AIRING_TREND = 300

/** Where the ids of the manga start, with room for more anime before them. */
private const val FIRST_MANGA = 1_000

private val TagOfGenre = mapOf(
    "Action" to "Swordplay",
    "Adventure" to "Travel",
    "Comedy" to "Slapstick",
    "Drama" to "Tragedy",
    "Fantasy" to "Magic",
    "Horror" to "Ghost",
    "Mahou Shoujo" to "Henshin",
    "Mecha" to "Robots",
    "Music" to "Band",
    "Mystery" to "Detective",
    "Psychological" to "Philosophy",
    "Romance" to "Love Triangle",
    "Sci-Fi" to "Space",
    "Slice of Life" to "Iyashikei",
    "Sports" to "School Club",
    "Supernatural" to "Youkai",
    "Thriller" to "Conspiracy",
)

private val Protagonists = listOf("Female Protagonist", "Male Protagonist", "Ensemble Cast")

private val CoverColors = listOf(
    "#e4a15d",
    "#5d8fe4",
    "#e45d78",
    "#43a18b",
    "#8d6bd6",
    "#d6c24a",
    "#50a1c9",
    "#c96f50",
    "#6fae4e",
    "#aeb4c4",
    "#35425f",
    "#f1c9d2",
)
