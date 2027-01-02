// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.media.data

import androidx.paging.PagingData
import androidx.paging.map
import dev.vlamikx.anikanso.core.common.Cached
import dev.vlamikx.anikanso.core.common.mapValue
import dev.vlamikx.anikanso.core.common.runSuspendCatching
import dev.vlamikx.anikanso.core.database.AppDatabase
import dev.vlamikx.anikanso.core.database.CacheTtl
import dev.vlamikx.anikanso.core.database.CatalogueItem
import dev.vlamikx.anikanso.core.database.CatalogueList
import dev.vlamikx.anikanso.core.database.CatalogueListStarts
import dev.vlamikx.anikanso.core.database.LibraryEntryWithMedia
import dev.vlamikx.anikanso.core.database.MediaDetailEntity
import dev.vlamikx.anikanso.core.database.NESTED_PAGE_SIZE
import dev.vlamikx.anikanso.core.database.PagedMedia
import dev.vlamikx.anikanso.core.database.PagedPerson
import dev.vlamikx.anikanso.core.database.STATS_SECTION
import dev.vlamikx.anikanso.core.database.StoredAiring
import dev.vlamikx.anikanso.core.database.StoredMediaSection
import dev.vlamikx.anikanso.core.database.THEME_SONGS_SECTION
import dev.vlamikx.anikanso.core.database.cached
import dev.vlamikx.anikanso.core.database.keepFailureWhile
import dev.vlamikx.anikanso.core.database.optionValues
import dev.vlamikx.anikanso.core.database.pages
import dev.vlamikx.anikanso.core.database.pagesByAdult
import dev.vlamikx.anikanso.core.database.storedAiring
import dev.vlamikx.anikanso.core.database.toCard
import dev.vlamikx.anikanso.core.model.MediaCard
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.PartialDate
import dev.vlamikx.anikanso.core.model.ScoreFormat
import dev.vlamikx.anikanso.core.model.Season
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.core.model.VoiceActorLanguage
import dev.vlamikx.anikanso.feature.media.domain.MediaEntry
import dev.vlamikx.anikanso.feature.media.domain.MediaLink
import dev.vlamikx.anikanso.feature.media.domain.MediaListContext
import dev.vlamikx.anikanso.feature.media.domain.MediaListItem
import dev.vlamikx.anikanso.feature.media.domain.MediaListKind
import dev.vlamikx.anikanso.feature.media.domain.MediaPage
import dev.vlamikx.anikanso.feature.media.domain.MediaRepository
import dev.vlamikx.anikanso.feature.media.domain.MediaSections
import dev.vlamikx.anikanso.feature.media.domain.MediaStudio
import dev.vlamikx.anikanso.feature.media.domain.MediaTag
import dev.vlamikx.anikanso.feature.media.domain.MediaTop
import dev.vlamikx.anikanso.feature.media.domain.MediaTracking
import dev.vlamikx.anikanso.feature.media.domain.ThemeSong
import dev.vlamikx.anikanso.feature.media.domain.Trailer
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlin.time.Clock
import kotlin.time.Instant

/** The pages, read from the card that any list may have stored and the details that this fills from [remote]. */
@ContributesBinding(AppScope::class)
@Inject
internal class MediaRepositoryImpl(
    private val remote: MediaRemoteDataSource,
    private val database: AppDatabase,
    private val clock: Clock,
) : MediaRepository {

    private val catalogue = database.catalogueDao()

    @OptIn(ExperimentalCoroutinesApi::class) // `flatMapLatest`.
    override fun page(mediaId: Int, refresh: Boolean): Flow<Cached<MediaPage>> = flow {
        // A refresh is asked for once, and not again each time adult content is turned on or off.
        var force = refresh
        val options = database.viewerDao().optionValues()
        val stored = showAdult.flatMapLatest { showAdult ->
            cached(
                row = storedPage(mediaId, showAdult),
                fetchedAt = { it.fetchedAt(now = clock.now()) },
                ttl = CacheTtl.MediaDetails,
                clock = clock,
                force = force.also { force = false },
                fetch = { remote.top(mediaId).map { store(it) } },
            ).keepFailureWhile { it is StoredPage.Shown && it.top == null }
        }
        val titleLanguage = options.map { it.titleLanguage }.distinctUntilChanged()
        catalogue.stampOpened(mediaId, clock.now())
        emitAll(
            combine(stored, titleLanguage) { page, language -> page.mapValue { it.toPage(language) } }
                .distinctUntilChanged(),
        )
    }

    @OptIn(ExperimentalCoroutinesApi::class) // `flatMapLatest`.
    override fun tracking(mediaId: Int): Flow<MediaTracking> {
        val library = database.libraryDao()
        // The entry is read after that is known, so it is never missed when the first fetch stores it.
        val isFetched = library.sync().map { it != null }.distinctUntilChanged()
        return combine(isFetched, database.viewerDao().optionValues(), ::Pair).flatMapLatest { (isFetched, options) ->
            combine(
                library.entriesWithStatusOrOf(emptySet(), setOf(mediaId), options.displayAdultContent),
                database.airingScheduleDao().storedAiring(clock),
            ) { entries, airing ->
                MediaTracking(entries.firstOrNull()?.toTracked(options.scoreFormat, airing), isFetched)
            }
        }.distinctUntilChanged()
    }

    @OptIn(ExperimentalCoroutinesApi::class) // `flatMapLatest`.
    override fun sections(
        mediaId: Int,
        voiceActors: VoiceActorLanguage,
        refresh: Boolean,
    ): Flow<Cached<MediaSections>> = flow {
        val stats = StoredMediaSection(mediaId, STATS_SECTION, StoredStats.serializer(), database)
        // As for the page.
        var force = refresh
        val options = database.viewerDao().optionValues()
        val stored = showAdult.flatMapLatest { showAdult ->
            val lists = SectionLists(mediaId, showAdult, voiceActors)
            CatalogueListStarts(lists.labels, stats, CacheTtl.MediaSections, database, clock)
                .items(MediaSections.SIZE, showAdult, force.also { force = false }) {
                    remote.sections(mediaId, voiceActors).map(lists::starts)
                }
                .map { lists to it }
        }
        emitAll(
            combine(stored, options) { (lists, items), values -> items.mapValue { lists.sections(it, values) } }
                .distinctUntilChanged(),
        )
    }

    override fun themeSongs(mediaId: Int, refresh: Boolean): Flow<Cached<List<ThemeSong>>> = flow {
        // Whether adult content is on is no matter here: whoever asks is on the page.
        if (catalogue.media(mediaId, showAdult = true).first()?.type != MediaType.ANIME) {
            emit(Cached.Content(emptyList(), refreshing = false))
            return@flow
        }
        val section = StoredMediaSection(mediaId, THEME_SONGS_SECTION, StoredThemeSongs.serializer(), database)
        emitAll(
            cached(
                row = section.value,
                fetchedAt = { it.fetchedAt },
                ttl = CacheTtl.MediaSections,
                clock = clock,
                force = refresh,
                fetch = {
                    remote.themeSongs(mediaId).fold(
                        // A logout may have deleted the title meanwhile.
                        onSuccess = { runSuspendCatching { section.store(it, clock.now()) } },
                        onFailure = { Result.failure(it) },
                    )
                },
            ).map { stored -> stored.mapValue { it.value.toThemeSongs() } }.distinctUntilChanged(),
        )
    }

    @OptIn(ExperimentalCoroutinesApi::class) // `flatMapLatest`.
    override fun list(
        mediaId: Int,
        kind: MediaListKind,
        voiceActors: VoiceActorLanguage,
        onRefreshed: (failure: Throwable?) -> Unit,
    ): Flow<PagingData<MediaListItem>> = isHidden(mediaId).flatMapLatest { isHidden ->
        // Nobody sees it, so AniList isn't asked for more.
        if (isHidden) flowOf(PagingData.empty()) else shownList(mediaId, kind, voiceActors, onRefreshed)
    }

    private fun shownList(
        mediaId: Int,
        kind: MediaListKind,
        voiceActors: VoiceActorLanguage,
        onRefreshed: (failure: Throwable?) -> Unit,
    ): Flow<PagingData<MediaListItem>> = pagesByAdult(showAdult) { showAdult ->
        val label = SectionLists(mediaId, showAdult, voiceActors).label(kind)
        val list = CatalogueList(
            label = label,
            ttl = CacheTtl.MediaSections,
            database = database,
            clock = clock,
            pageSize = NESTED_PAGE_SIZE,
        ) { page -> remote.listPage(mediaId, kind, voiceActors, page) }
        when (kind) {
            MediaListKind.CHARACTERS, MediaListKind.STAFF ->
                list.pages(onRefreshed) { database.pagedListDao().people(label) }.map { it.toPeople(kind) }

            MediaListKind.RELATIONS, MediaListKind.RECOMMENDATIONS ->
                list.pages(onRefreshed) { database.pagedListDao().media(label, showAdult) }.map { it.toTitles(kind) }
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class) // `flatMapLatest`.
    override fun listContext(mediaId: Int): Flow<MediaListContext> =
        database.viewerDao().optionValues().flatMapLatest { options ->
            combine(
                catalogue.media(mediaId, options.displayAdultContent),
                isHidden(mediaId),
            ) { media, isHidden ->
                MediaListContext(
                    media = media?.toCard(),
                    titleLanguage = options.titleLanguage,
                    nameLanguage = options.staffNameLanguage,
                    isHidden = isHidden,
                )
            }
        }.distinctUntilChanged()

    private val showAdult: Flow<Boolean>
        get() = database.viewerDao().optionValues().map { it.displayAdultContent }.distinctUntilChanged()

    /** Whether the media is known to be adult while adult content is off. */
    private fun isHidden(mediaId: Int): Flow<Boolean> =
        combine(catalogue.isAdult(mediaId), showAdult) { isAdult, showAdult -> isAdult == true && !showAdult }
            .distinctUntilChanged()

    /** Null while there is no card. That it's hidden is something to show too, and no reason to ask AniList. */
    @OptIn(ExperimentalCoroutinesApi::class) // `flatMapLatest`.
    private fun storedPage(mediaId: Int, showAdult: Boolean): Flow<StoredPage?> =
        catalogue.isAdult(mediaId).distinctUntilChanged().flatMapLatest { isAdult ->
            if (isAdult == true && !showAdult) {
                flowOf(StoredPage.Hidden)
            } else {
                catalogue.mediaWithDetail(mediaId, showAdult).map { row ->
                    row?.let {
                        StoredPage.Shown(
                            it.media.toCard(),
                            it.detail?.toTop(it.media.type, showAdult),
                            it.detail?.fetchedAt,
                        )
                    }
                }
            }
        }.distinctUntilChanged()

    private suspend fun store(top: FetchedTop) {
        val now = clock.now()
        catalogue.upsertDetail(top.card, top.toEntity(fetchedAt = now, lastOpenedAt = now))
    }
}

private fun LibraryEntryWithMedia.toTracked(scoreFormat: ScoreFormat, airing: StoredAiring) = MediaEntry(
    status = entry.status,
    progress = entry.progress,
    scoreRaw = entry.scoreRaw,
    scoreFormat = scoreFormat,
    airedEpisodes = airing.airedEpisodes(media.toCard()),
)

private fun PagingData<PagedPerson>.toPeople(kind: MediaListKind): PagingData<MediaListItem> = map {
    val person = CatalogueItem.Person(it.person.toCard(), it.edge)
    if (kind == MediaListKind.CHARACTERS) {
        MediaListItem.Character(it.position, person.toCharacter())
    } else {
        MediaListItem.Staff(it.position, person.toStaff())
    }
}

private fun PagingData<PagedMedia>.toTitles(kind: MediaListKind): PagingData<MediaListItem> = map {
    val media = CatalogueItem.Media(it.media.toCard(), it.edge)
    MediaListItem.Title(it.position, media.card, if (kind == MediaListKind.RELATIONS) media.relation() else null)
}

/** What the database has for a page. */
private sealed interface StoredPage {
    data object Hidden : StoredPage

    data class Shown(val media: MediaCard, val top: MediaTop?, val topFetchedAt: Instant?) : StoredPage
}

/** A hidden page is never too old, and a card without its details always is. */
private fun StoredPage.fetchedAt(now: Instant): Instant = when (this) {
    StoredPage.Hidden -> now
    is StoredPage.Shown -> topFetchedAt ?: Instant.DISTANT_PAST
}

private fun StoredPage.toPage(titleLanguage: TitleLanguage): MediaPage = when (this) {
    StoredPage.Hidden -> MediaPage.Hidden
    is StoredPage.Shown -> MediaPage.Shown(media, titleLanguage, top)
}

private fun MediaDetailEntity.toTop(type: MediaType, showAdult: Boolean) = MediaTop(
    bannerImage = bannerImage,
    duration = duration,
    meanScore = meanScore,
    popularity = popularity,
    favourites = favourites,
    isFavouriteBlocked = isFavouriteBlocked,
    description = description,
    trailer = trailer(),
    startDate = partialDate(startYear, startMonth, startDay),
    endDate = partialDate(endYear, endMonth, endDay),
    // Only anime have Seasons, whatever AniList says of a manga.
    season = season?.takeIf { type == MediaType.ANIME }?.let { season -> seasonYear?.let { Season(season, it) } },
    studios = studios.filter { it.isMain }.map { MediaStudio(it.id, it.name) },
    producers = studios.filterNot { it.isMain }.map { MediaStudio(it.id, it.name) },
    source = source,
    synonyms = synonyms,
    tags = tags.filter { showAdult || !it.isAdult }
        .sortedByDescending { it.rank ?: 0 }
        .map { MediaTag(it.name, it.rank, it.description, isSpoiler = it.isMediaSpoiler || it.isGeneralSpoiler) },
    links = externalLinks.filter { !it.isDisabled && it.url.isWebAddress() }
        .sortedByDescending { it.isStreaming }
        .map { MediaLink(it.url, it.site, it.language, it.isStreaming) },
)

/** Anything else, such as `intent:`, could make the device do something else than open a page. */
private fun String.isWebAddress(): Boolean =
    startsWith("https://", ignoreCase = true) || startsWith("http://", ignoreCase = true)

/** Null for a site that the app knows no address of. */
private fun MediaDetailEntity.trailer(): Trailer? = when (trailerSite) {
    "youtube" -> Trailer("https://www.youtube.com/watch?v=$trailerId", "YouTube", trailerThumbnail)
    "dailymotion" -> Trailer("https://www.dailymotion.com/video/$trailerId", "Dailymotion", trailerThumbnail)
    else -> null
}

private fun partialDate(year: Int?, month: Int?, day: Int?): PartialDate? = year?.let { PartialDate(it, month, day) }

private fun FetchedTop.toEntity(fetchedAt: Instant, lastOpenedAt: Instant) = MediaDetailEntity(
    mediaId = card.id,
    synonyms = synonyms,
    bannerImage = bannerImage,
    description = description,
    startYear = startDate.year,
    startMonth = startDate.month,
    startDay = startDate.day,
    endYear = endDate.year,
    endMonth = endDate.month,
    endDay = endDate.day,
    season = season,
    seasonYear = seasonYear,
    duration = duration,
    source = source,
    meanScore = meanScore,
    popularity = popularity,
    favourites = favourites,
    isFavouriteBlocked = isFavouriteBlocked,
    trailerId = trailer?.id,
    trailerSite = trailer?.site,
    trailerThumbnail = trailer?.thumbnail,
    genres = card.genres,
    tags = tags,
    studios = studios,
    externalLinks = externalLinks,
    fetchedAt = fetchedAt,
    lastOpenedAt = lastOpenedAt,
)
