// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.discover.data

import com.apollographql.apollo.ApolloClient
import com.apollographql.apollo.api.Optional
import com.apollographql.apollo.api.Query
import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.common.Lane
import dev.vlamikx.anikanso.core.database.CatalogueItem
import dev.vlamikx.anikanso.core.database.CataloguePage
import dev.vlamikx.anikanso.core.model.Chart
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.PersonCard
import dev.vlamikx.anikanso.core.model.PersonKind
import dev.vlamikx.anikanso.core.model.Season
import dev.vlamikx.anikanso.core.network.executeForData
import dev.vlamikx.anikanso.core.network.graphql.fragment.MediaCardFields
import dev.vlamikx.anikanso.core.network.graphql.type.MediaSort
import dev.vlamikx.anikanso.core.network.inLane
import dev.vlamikx.anikanso.core.network.toMediaCard
import dev.vlamikx.anikanso.core.network.toPersonCard
import dev.vlamikx.anikanso.feature.discover.data.graphql.CharacterSearchQuery
import dev.vlamikx.anikanso.feature.discover.data.graphql.ChartPageQuery
import dev.vlamikx.anikanso.feature.discover.data.graphql.GenreCollectionQuery
import dev.vlamikx.anikanso.feature.discover.data.graphql.MediaSearchQuery
import dev.vlamikx.anikanso.feature.discover.data.graphql.MediaTagCollectionQuery
import dev.vlamikx.anikanso.feature.discover.data.graphql.StaffSearchQuery
import dev.vlamikx.anikanso.feature.discover.data.graphql.StudioSearchQuery
import dev.zacsweers.metro.Inject
import dev.vlamikx.anikanso.core.network.graphql.type.MediaFormat as ApiMediaFormat
import dev.vlamikx.anikanso.core.network.graphql.type.MediaSeason as ApiMediaSeason
import dev.vlamikx.anikanso.core.network.graphql.type.MediaStatus as ApiMediaStatus
import dev.vlamikx.anikanso.core.network.graphql.type.MediaType as ApiMediaType

/** Asks AniList, with the operations in `src/commonMain/graphql`. */
@Inject
internal class ApolloDiscoverRemoteDataSource(private val client: ApolloClient) : DiscoverRemoteDataSource {

    override suspend fun chart(chart: Chart, page: Int, showAdult: Boolean, lane: Lane): Result<CataloguePage> =
        fetch(chart.query(page, showAdult), lane) { it.toCataloguePage() }

    override suspend fun season(season: Season, page: Int, showAdult: Boolean, lane: Lane): Result<CataloguePage> =
        fetch(season.query(page, showAdult), lane) { it.toCataloguePage() }

    override suspend fun searchMedia(
        search: MediaSearch,
        page: Int,
        showAdult: Boolean,
        lane: Lane,
    ): Result<CataloguePage> = fetch(search.query(page, showAdult), lane) { data ->
        val media = data.Page?.media?.map { it?.mediaCardFields }
        media?.toMediaPage(data.Page.pageInfo?.hasNextPage)
    }

    override suspend fun searchPeople(kind: PersonKind, query: String, page: Int, lane: Lane): Result<CataloguePage> =
        when (kind) {
            PersonKind.CHARACTER -> fetch(CharacterSearchQuery(page, query), lane) { data ->
                val people = data.Page?.characters?.map { it?.characterCardFields?.toPersonCard() }
                people?.toPeoplePage(data.Page.pageInfo?.hasNextPage)
            }

            PersonKind.STAFF -> fetch(StaffSearchQuery(page, query), lane) { data ->
                val people = data.Page?.staff?.map { it?.staffCardFields?.toPersonCard() }
                people?.toPeoplePage(data.Page.pageInfo?.hasNextPage)
            }

            PersonKind.STUDIO -> fetch(StudioSearchQuery(page, query), lane) { data ->
                val people = data.Page?.studios?.map { it?.studioCardFields?.toPersonCard() }
                people?.toPeoplePage(data.Page.pageInfo?.hasNextPage)
            }
        }

    override suspend fun genres(lane: Lane): Result<List<String>> =
        fetch(GenreCollectionQuery(), lane) { data -> data.GenreCollection?.filterNotNull()?.ifEmpty { null } }

    override suspend fun tags(lane: Lane): Result<List<StoredTag>> = fetch(MediaTagCollectionQuery(), lane) { data ->
        data.MediaTagCollection?.mapNotNull { it?.toStoredTag() }?.ifEmpty { null }
    }

    /**
     * Sends [query] and reads the answer. A partial answer may leave out what was asked for, for which [read] gives null.
     * That isn't the same as an empty page, which would replace what is already stored.
     */
    private suspend fun <D : Query.Data, T : Any> fetch(query: Query<D>, lane: Lane, read: (D) -> T?): Result<T> =
        client.query(query).inLane(lane).executeForData().fold(
            onSuccess = { data -> read(data)?.let { Result.success(it) } ?: Result.failure(AppError.Unknown()) },
            onFailure = { Result.failure(it) },
        )
}

/** A tag that doesn't say whether it is adult counts as one, so that no Guest sees it. */
private fun MediaTagCollectionQuery.MediaTagCollection.toStoredTag() =
    StoredTag(name, category.orEmpty(), isAdult = isAdult != false)

private fun ChartPageQuery.Data.toCataloguePage(): CataloguePage? =
    Page?.media?.map { it?.mediaCardFields }?.toMediaPage(Page.pageInfo?.hasNextPage)

private fun List<MediaCardFields?>.toMediaPage(hasNextPage: Boolean?) =
    CataloguePage(mapNotNull { it?.toMediaCard()?.let(CatalogueItem::Media) }, hasNextPage ?: false)

private fun List<PersonCard?>.toPeoplePage(hasNextPage: Boolean?) =
    CataloguePage(mapNotNull { it?.let(CatalogueItem::Person) }, hasNextPage ?: false)

private fun MediaType.toApi(): ApiMediaType = when (this) {
    MediaType.ANIME -> ApiMediaType.ANIME
    MediaType.MANGA -> ApiMediaType.MANGA
}

/** No Chart names a format, so those of manga have the light novels and the one-shots too. */
private fun Chart.query(page: Int, showAdult: Boolean) = ChartPageQuery(
    page = page,
    type = type.toApi(),
    sort = when (this) {
        Chart.TRENDING_ANIME, Chart.TRENDING_MANGA -> listOf(MediaSort.TRENDING_DESC, MediaSort.POPULARITY_DESC)
        Chart.POPULAR_ANIME, Chart.POPULAR_MANGA, Chart.POPULAR_MANHWA -> listOf(MediaSort.POPULARITY_DESC)
        Chart.TOP_100_ANIME, Chart.TOP_100_MANGA -> listOf(MediaSort.SCORE_DESC)
    },
    country = if (this == Chart.POPULAR_MANHWA) Optional.present("KR") else Optional.absent(),
    isAdult = adultFilter(showAdult),
)

private fun Season.query(page: Int, showAdult: Boolean) = ChartPageQuery(
    page = page,
    type = ApiMediaType.ANIME,
    sort = listOf(MediaSort.POPULARITY_DESC),
    // The names of `core:model`'s enums are AniList's own.
    season = Optional.present(ApiMediaSeason.valueOf(season.name)),
    seasonYear = Optional.present(year),
    formats = Optional.present(SeasonFormats.map { ApiMediaFormat.valueOf(it.name) }),
    isAdult = adultFilter(showAdult),
)

private fun MediaSearch.query(page: Int, showAdult: Boolean) = MediaSearchQuery(
    page = page,
    search = Optional.presentIfNotNull(query.ifEmpty { null }),
    type = type.toApi(),
    sort = listOf(
        when (order) {
            MediaOrder.RELEVANCE -> MediaSort.SEARCH_MATCH
            MediaOrder.POPULARITY -> MediaSort.POPULARITY_DESC
            MediaOrder.SCORE -> MediaSort.SCORE_DESC
            MediaOrder.TRENDING -> MediaSort.TRENDING_DESC
            MediaOrder.NEWEST -> MediaSort.START_DATE_DESC
            MediaOrder.TITLE_ROMAJI -> MediaSort.TITLE_ROMAJI
            MediaOrder.TITLE_ENGLISH -> MediaSort.TITLE_ENGLISH
            MediaOrder.TITLE_NATIVE -> MediaSort.TITLE_NATIVE
        },
    ),
    formats = filters.formats.map { ApiMediaFormat.valueOf(it.name) }.orAbsent(),
    statuses = filters.statuses.map { ApiMediaStatus.valueOf(it.name) }.orAbsent(),
    startsAfter = Optional.presentIfNotNull(filters.fromYear?.let { lastDayOf(it - 1) }),
    startsBefore = Optional.presentIfNotNull(filters.toYear?.let { beforeAnyDayOf(it + 1) }),
    genres = filters.genres.toList().orAbsent(),
    excludedGenres = filters.excludedGenres.toList().orAbsent(),
    tags = filters.tags.toList().orAbsent(),
    excludedTags = filters.excludedTags.toList().orAbsent(),
    country = Optional.presentIfNotNull(filters.country?.code),
    isAdult = adultFilter(showAdult),
)

private fun <T> List<T>.orAbsent(): Optional<List<T>?> = Optional.presentIfNotNull(ifEmpty { null })

// AniList's dates are numbers, such as 20260115, where 0 stands for a month or a day that isn't known. Its two filters
// leave out the date they name, and a title of which only the year is known, such as 20260000, has to pass both.
private fun lastDayOf(year: Int): Int = year * DATE_YEAR + LAST_DAY
private fun beforeAnyDayOf(year: Int): Int = year * DATE_YEAR

private const val DATE_YEAR = 10_000
private const val LAST_DAY = 1231

/** AniList gives every media when the filter is left out, and the adult ones alone when it is true. */
private fun adultFilter(showAdult: Boolean): Optional<Boolean?> =
    if (showAdult) Optional.absent() else Optional.present(false)
