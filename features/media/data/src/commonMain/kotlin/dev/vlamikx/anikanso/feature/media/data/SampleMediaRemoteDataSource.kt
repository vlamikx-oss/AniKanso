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
import dev.vlamikx.anikanso.core.model.VoiceActorLanguage
import dev.vlamikx.anikanso.core.model.nameIn
import dev.vlamikx.anikanso.core.sample.SampleData
import dev.vlamikx.anikanso.core.sample.SampleMedia
import dev.vlamikx.anikanso.core.sample.studiosOf
import dev.zacsweers.metro.Inject

/**
 * Answers from the invented catalogue of the Offline sample, at once and always (ADR-0070). No test uses it. What the
 * catalogue doesn't say about a title comes from its id, so it is the same on each visit.
 */
@Inject
internal class SampleMediaRemoteDataSource(private val sample: SampleData) : MediaRemoteDataSource {

    override suspend fun top(mediaId: Int, lane: Lane): Result<FetchedTop> = of(mediaId) { it.top() }

    override suspend fun sections(mediaId: Int, voiceActors: VoiceActorLanguage, lane: Lane): Result<FetchedSections> =
        of(mediaId) { sample.sectionsOf(it, voiceActors) }

    override suspend fun characters(
        mediaId: Int,
        voiceActors: VoiceActorLanguage,
        page: Int,
        lane: Lane,
    ): Result<FetchedPage<FetchedCharacter>> = of(mediaId) { sample.charactersOf(it, voiceActors).page(page).of(it) }

    override suspend fun staff(mediaId: Int, page: Int, lane: Lane): Result<FetchedPage<FetchedStaff>> =
        of(mediaId) { sample.staffOf(it).page(page).of(it) }

    override suspend fun relations(mediaId: Int, lane: Lane): Result<FetchedPage<FetchedRelation>> =
        of(mediaId) { FetchedPage(sample.relationsOf(it), hasNextPage = false).of(it) }

    override suspend fun recommendations(
        mediaId: Int,
        page: Int,
        lane: Lane,
    ): Result<FetchedPage<FetchedRecommendation>> = of(mediaId) { sample.recommendationsOf(it).page(page).of(it) }

    override suspend fun themeSongs(mediaId: Int): Result<StoredThemeSongs> = of(mediaId, ::themeSongsOf)

    private inline fun <T> of(mediaId: Int, read: (SampleMedia) -> T): Result<T> {
        val media = sample.media.find { it.card.id == mediaId } ?: return Result.failure(AppError.NotFound())
        return Result.success(read(media))
    }

    private fun SampleMedia.top(): FetchedTop {
        val isAnime = card.type == MediaType.ANIME
        val season = season
        return FetchedTop(
            card = card,
            synonyms = listOfNotNull(card.title.english?.let { "$it: The Sample" }),
            description = description(),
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
            trailer = trailer(),
            tags = tags(),
            studios = studios(),
            externalLinks = links(),
        )
    }

    /** Each links to a character on AniList, which the app opens itself. Every second one is long, with a spoiler too. */
    private fun SampleMedia.description(): String {
        val character = sample.characters.first()
        val link = "https://anilist.co/character/${character.id}/A-Slug"
        val start = "<p>An invented story about <i>${card.title.romaji}</i>, with " +
            "<a href='$link'>${character.nameIn(language = null)}</a> in it.<br><br>Nobody has ever seen it, and " +
            "<b>everybody</b> has an opinion on how it ends."
        if (card.id % 2 != 0) return "$start</p>"
        return "$start Some say that the lamp at the end of the pier goes out, and some that it was never lit. A few " +
            "have written long letters about it, which the post office keeps in a drawer of its own.</p>" +
            "<p>In the last chapter, <span class='markdown_spoiler'><span>the lamp turns out to be the moon, as " +
            "<a href='https://example.com/moon'>the keeper</a> knew all along</span></span>.</p>" +
            "<p>(Source: <a href='https://example.com/'>The Pier Gazette</a>)</p>"
    }

    /** Two of three have one, on one site or the other. There is no still, as the sample has no pictures. */
    private fun SampleMedia.trailer(): FetchedTrailer? = when (card.id % TRAILER_KINDS) {
        0 -> FetchedTrailer("sample", "youtube", thumbnail = null)
        1 -> FetchedTrailer("sample", "dailymotion", thumbnail = null)
        else -> null
    }

    /** The last one of its own is a spoiler. Every second title has all the others too, the adult one included. */
    private fun SampleMedia.tags(): List<StoredTag> {
        val names = if (card.id % 2 == 0) (tags + sample.tags.map { it.name }).distinct() else tags
        return names.mapIndexed { index, name ->
            StoredTag(
                id = SampleData.FIRST_ID + index,
                name = name,
                rank = BEST_RANK - index * RANK_STEP,
                description = "An invented description of what “$name” means.",
                isMediaSpoiler = index == tags.lastIndex,
                isGeneralSpoiler = index == names.lastIndex,
                isAdult = sample.tags.any { it.name == name && it.isAdult },
            )
        }
    }

    private fun SampleMedia.links(): List<StoredLink> {
        val site = StoredLink("https://example.com/", "Official Site", false, "Japanese", isDisabled = false)
        val gone = StoredLink("https://example.com/gone", "Gone", true, language = null, isDisabled = true)
        val streams = listOf("Sample Stream" to null, "Another Stream" to "English").map { (name, language) ->
            StoredLink("https://example.com/watch", name, isStreaming = true, language, isDisabled = false)
        }
        return listOf(site, gone) + streams
    }

    private fun SampleMedia.studios(): List<StoredStudio> = sample.studiosOf(this).map {
        StoredStudio(it.studio.id, it.studio.name.full.orEmpty(), isMain = it.isMain, isAnimationStudio = it.isMain)
    }
}

private fun <T> FetchedPage<T>.of(media: SampleMedia): FetchedPage<T> = copy(owner = media.card)

private fun <T> List<T>.of(id: Int): T = this[id % size]

private const val MONTHS_PER_SEASON = 3
private const val LATEST_FIRST_DAY = 14
private const val EPISODE_MINUTES = 24
private const val MOVIE_MINUTES = 90
private const val MOVIE_MINUTES_SPREAD = 40
private const val FOLLOWERS_PER_FAVOURITE = 35
private const val BEST_RANK = 97
private const val RANK_STEP = 4
private const val TRAILER_KINDS = 3
