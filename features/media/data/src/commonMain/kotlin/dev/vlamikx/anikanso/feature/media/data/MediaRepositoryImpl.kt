// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.media.data

import dev.vlamikx.anikanso.core.common.Cached
import dev.vlamikx.anikanso.core.common.mapValue
import dev.vlamikx.anikanso.core.database.AppDatabase
import dev.vlamikx.anikanso.core.database.CacheTtl
import dev.vlamikx.anikanso.core.database.MediaDetailEntity
import dev.vlamikx.anikanso.core.database.cached
import dev.vlamikx.anikanso.core.database.optionValues
import dev.vlamikx.anikanso.core.database.toCard
import dev.vlamikx.anikanso.core.model.MediaCard
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.feature.media.domain.MediaPage
import dev.vlamikx.anikanso.feature.media.domain.MediaRepository
import dev.vlamikx.anikanso.feature.media.domain.MediaTop
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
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
    override fun page(mediaId: Int, refresh: Boolean): Flow<Cached<MediaPage>> {
        val options = database.viewerDao().optionValues()
        val stored = options.map { it.displayAdultContent }.distinctUntilChanged().flatMapLatest { showAdult ->
            cached(
                row = storedPage(mediaId, showAdult),
                fetchedAt = { it.fetchedAt(now = clock.now()) },
                ttl = CacheTtl.MediaDetails,
                clock = clock,
                force = refresh,
                fetch = { remote.top(mediaId).map { store(it) } },
            )
        }
        val titleLanguage = options.map { it.titleLanguage }.distinctUntilChanged()
        return combine(stored, titleLanguage) { page, language -> page.mapValue { it.toPage(language) } }
            .distinctUntilChanged()
            .onStart { catalogue.stampOpened(mediaId, clock.now()) }
    }

    /** Null while there is no card. That it's hidden is something to show too, and no reason to ask AniList. */
    @OptIn(ExperimentalCoroutinesApi::class) // `flatMapLatest`.
    private fun storedPage(mediaId: Int, showAdult: Boolean): Flow<StoredPage?> =
        catalogue.isAdult(mediaId).distinctUntilChanged().flatMapLatest { isAdult ->
            if (isAdult == true && !showAdult) {
                flowOf(StoredPage.Hidden)
            } else {
                catalogue.mediaWithDetail(mediaId, showAdult).map { row ->
                    row?.let { StoredPage.Shown(it.media.toCard(), it.detail?.toTop(), it.detail?.fetchedAt) }
                }
            }
        }.distinctUntilChanged()

    private suspend fun store(top: FetchedTop) {
        val now = clock.now()
        catalogue.upsertDetail(top.card, top.toEntity(fetchedAt = now, lastOpenedAt = now))
    }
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

private fun MediaDetailEntity.toTop() = MediaTop(bannerImage, duration, meanScore, popularity, favourites)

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
