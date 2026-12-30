// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.profile.data

import dev.vlamikx.anikanso.core.common.Lane
import dev.vlamikx.anikanso.core.database.AppDatabase
import dev.vlamikx.anikanso.core.model.MediaFormat
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.PersonCard
import dev.vlamikx.anikanso.core.model.ScoreFormat
import dev.vlamikx.anikanso.core.model.VoiceActorLanguage
import dev.vlamikx.anikanso.core.model.nameIn
import dev.vlamikx.anikanso.core.model.shownScore
import dev.vlamikx.anikanso.core.sample.SampleData
import dev.vlamikx.anikanso.core.sample.SampleLibraryEntry
import dev.vlamikx.anikanso.core.sample.SampleMedia
import dev.vlamikx.anikanso.core.sample.castOf
import dev.vlamikx.anikanso.core.sample.crewOf
import dev.vlamikx.anikanso.core.sample.studiosOf
import dev.vlamikx.anikanso.feature.profile.domain.Stats
import dev.vlamikx.anikanso.feature.profile.domain.StatsGroup
import dev.vlamikx.anikanso.feature.profile.domain.StatsPerson
import dev.vlamikx.anikanso.feature.profile.domain.StatsStudio
import dev.vlamikx.anikanso.feature.profile.domain.StatsTag
import dev.vlamikx.anikanso.feature.profile.domain.TypeStats
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.flow.first
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * Answers with the Stats of the sample Library, at once and always (ADR-0070). Its scores are in the Score format that
 * the Viewer in the [database] has now.
 */
@Inject
internal class SampleProfileRemoteDataSource(private val sample: SampleData, private val database: AppDatabase) :
    ProfileRemoteDataSource {

    /** The tags by their name, which is all that the sample knows them by. */
    private val tags = sample.tags
        .mapIndexed { index, tag -> StatsTag(SampleData.FIRST_ID + index, tag.name, tag.isAdult) }
        .associateBy { it.name }

    override suspend fun stats(lane: Lane): Result<ViewerStats> {
        val format = database.viewerDao().viewer().first()?.scoreFormat ?: sample.viewer.scoreFormat
        val stats = Stats(format, statsOf(MediaType.ANIME, format), statsOf(MediaType.MANGA, format))
        return Result.success(ViewerStats(sample.viewer.id, stats))
    }

    private fun statsOf(type: MediaType, scoreFormat: ScoreFormat): TypeStats {
        val media = sample.media.associateBy { it.card.id }
        val library = sample.library.map { SampleTitle(it, media.getValue(it.mediaId)) }
            .filter { it.media.card.type == type }
        // AniList counts a planned title in the statuses alone.
        val begun = library.filter { it.entry.status != MediaListStatus.PLANNING }
        val scores = begun.scores()
        val mean = scores.mean()
        val isAnime = type == MediaType.ANIME
        val parts = begun.sumOf { it.parts }
        return TypeStats(
            titles = begun.size,
            meanScore = mean,
            standardDeviation = if (scores.isEmpty()) 0.0 else sqrt(scores.map { (it - mean).pow(2) }.average()),
            minutesWatched = if (isAnime) begun.sumOf { it.amount } else 0,
            episodesWatched = if (isAnime) parts else 0,
            chaptersRead = if (isAnime) 0 else parts,
            volumesRead = if (isAnime) 0 else parts / CHAPTERS_PER_VOLUME,
            scores = begun.groupsBy { listOfNotNull(scoreFormat.bucketOf(it.entry.scoreRaw)) },
            lengths = begun.groupsBy { title -> listOfNotNull(title.media.length?.let { lengthBucket(it, type) }) },
            statuses = library.groupsBy { listOf(it.entry.status) },
            formats = begun.groupsBy { listOfNotNull(it.media.card.format) },
            countries = begun.groupsBy { listOf(it.media.country) },
            releaseYears = begun.groupsBy { listOfNotNull(it.media.card.startYear) },
            startYears = begun.groupsBy { listOfNotNull(it.entry.startedOn?.year) },
            genres = begun.groupsBy { it.media.card.genres },
            tags = begun.groupsBy { title -> title.media.tags.map(tags::getValue) },
            staff = begun.groupsBy { crewOf(it.media) },
            voiceActors = begun.groupsBy { voiceActorsOf(it.media) },
            studios = begun.groupsBy { studiosOf(it.media) },
        )
    }

    private fun crewOf(media: SampleMedia): List<StatsPerson> =
        sample.crewOf(media).map { it.person.toStatsPerson() }.distinct()

    /** Those of the language that someone who never picked another one hears. */
    private fun voiceActorsOf(media: SampleMedia): List<StatsPerson> =
        sample.castOf(media, VoiceActorLanguage.JAPANESE).mapNotNull { it.voiceActor?.toStatsPerson() }.distinct()

    /** AniList counts a title for the studios that made it, and not for its producers. */
    private fun studiosOf(media: SampleMedia): List<StatsStudio> = sample.studiosOf(media).filter { it.isMain }
        .map { StatsStudio(it.studio.id, it.studio.nameIn(language = null)) }

    private fun PersonCard.toStatsPerson() = StatsPerson(id, nameIn(sample.viewer.staffNameLanguage), image = null)
}

private class SampleTitle(val entry: SampleLibraryEntry, val media: SampleMedia) {
    /** The episodes watched or the chapters read, every time through. */
    val parts: Int = entry.progress + entry.rewatches * (media.length ?: 0)

    /** The minutes watched, or the chapters read. */
    val amount: Int = when {
        media.card.type == MediaType.MANGA -> parts
        media.card.format == MediaFormat.MOVIE -> parts * MOVIE_MINUTES
        else -> parts * EPISODE_MINUTES
    }
}

private val SampleMedia.length: Int? get() = card.episodes ?: card.chapters

private fun List<SampleTitle>.scores(): List<Int> = map { it.entry.scoreRaw }.filter { it > 0 }

private fun List<Int>.mean(): Double = if (isEmpty()) 0.0 else average()

/** A group for each key that [keysOf] gives a title, the largest first. */
private fun <Key> List<SampleTitle>.groupsBy(keysOf: (SampleTitle) -> List<Key>): List<StatsGroup<Key>> =
    flatMap { title -> keysOf(title).map { it to title } }
        .groupBy({ it.first }, { it.second })
        .map { (key, titles) -> StatsGroup(key, titles.size, titles.scores().mean(), titles.sumOf { it.amount }) }
        .sortedByDescending { it.titles }

/** AniList's bucket of a [raw] score: the score as it shows, but 85 for 8.5. Null for an unscored title. */
private fun ScoreFormat.bucketOf(raw: Int): Int? =
    if (this == ScoreFormat.POINT_10_DECIMAL) raw.takeIf { it > 0 } else shownScore(raw)?.toInt()

private const val EPISODE_MINUTES = 24
private const val MOVIE_MINUTES = 100
private const val CHAPTERS_PER_VOLUME = 9
