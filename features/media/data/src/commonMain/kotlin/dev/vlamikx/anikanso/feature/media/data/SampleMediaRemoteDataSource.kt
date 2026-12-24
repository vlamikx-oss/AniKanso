// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.media.data

import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.common.Lane
import dev.vlamikx.anikanso.core.database.StoredLink
import dev.vlamikx.anikanso.core.database.StoredStudio
import dev.vlamikx.anikanso.core.database.StoredTag
import dev.vlamikx.anikanso.core.model.MediaFormat
import dev.vlamikx.anikanso.core.model.MediaSource
import dev.vlamikx.anikanso.core.model.MediaStatus
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.sample.SampleData
import dev.vlamikx.anikanso.core.sample.SampleMedia
import dev.zacsweers.metro.Inject

/**
 * Answers from the invented catalogue of the Offline sample, at once and always (ADR-0070). No test uses it. What the
 * catalogue doesn't say about a title comes from its id, so it is the same on each visit.
 */
@Inject
internal class SampleMediaRemoteDataSource(private val sample: SampleData) : MediaRemoteDataSource {

    override suspend fun top(mediaId: Int, lane: Lane): Result<FetchedTop> {
        val media = sample.media.find { it.card.id == mediaId } ?: return Result.failure(AppError.NotFound())
        return Result.success(media.top())
    }

    private fun SampleMedia.top(): FetchedTop {
        val isAnime = card.type == MediaType.ANIME
        val season = season
        return FetchedTop(
            card = card,
            synonyms = listOfNotNull(card.title.english?.let { "$it: The Sample" }),
            description = "An invented story about <i>${card.title.romaji}</i>.<br><br>Nobody has ever seen it, and " +
                "<b>everybody</b> has an opinion on how it ends.",
            startDate = FetchedDate(
                year = card.startYear,
                month = season?.let { it.season.ordinal * MONTHS_PER_SEASON + 1 },
                day = season?.let { 1 + card.id % LATEST_FIRST_DAY },
            ),
            endDate = if (card.status == MediaStatus.FINISHED) FetchedDate(card.startYear?.plus(1)) else FetchedDate(),
            season = season?.season,
            seasonYear = season?.year,
            duration = when {
                !isAnime -> null
                card.format == MediaFormat.MOVIE -> MOVIE_MINUTES + card.id % MOVIE_MINUTES_SPREAD
                else -> EPISODE_MINUTES
            },
            source = if (isAnime) MediaSource.entries.of(card.id) else MediaSource.ORIGINAL,
            meanScore = card.weightedScore?.let { it + 1 },
            popularity = popularity,
            favourites = popularity / FOLLOWERS_PER_FAVOURITE,
            tags = tags.mapIndexed { index, name -> tag(index, name) },
            studios = if (isAnime) studios() else emptyList(),
            externalLinks = listOf(
                StoredLink("https://example.com/", "Example", isStreaming = isAnime, "Japanese", isDisabled = false),
            ),
        )
    }

    /** The last one is a spoiler. */
    private fun SampleMedia.tag(index: Int, name: String) = StoredTag(
        id = SampleData.FIRST_ID + index,
        name = name,
        rank = BEST_RANK - index * RANK_STEP,
        description = "An invented tag.",
        isMediaSpoiler = index == tags.lastIndex,
        isGeneralSpoiler = false,
        isAdult = false,
    )

    private fun SampleMedia.studios(): List<StoredStudio> = listOf(true, false).map { isMain ->
        val studio = sample.studios.of(if (isMain) card.id else card.id + 1)
        StoredStudio(studio.id, studio.name.full.orEmpty(), isMain = isMain, isAnimationStudio = isMain)
    }
}

private fun <T> List<T>.of(id: Int): T = this[id % size]

private const val MONTHS_PER_SEASON = 3
private const val LATEST_FIRST_DAY = 14
private const val EPISODE_MINUTES = 24
private const val MOVIE_MINUTES = 90
private const val MOVIE_MINUTES_SPREAD = 40
private const val FOLLOWERS_PER_FAVOURITE = 35
private const val BEST_RANK = 97
private const val RANK_STEP = 7
