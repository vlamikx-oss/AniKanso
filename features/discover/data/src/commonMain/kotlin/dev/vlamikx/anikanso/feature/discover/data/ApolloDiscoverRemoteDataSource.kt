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
import dev.vlamikx.anikanso.feature.discover.data.graphql.MediaSearchQuery
import dev.vlamikx.anikanso.feature.discover.data.graphql.StaffSearchQuery
import dev.vlamikx.anikanso.feature.discover.data.graphql.StudioSearchQuery
import dev.zacsweers.metro.Inject
import dev.vlamikx.anikanso.core.network.graphql.type.MediaFormat as ApiMediaFormat
import dev.vlamikx.anikanso.core.network.graphql.type.MediaSeason as ApiMediaSeason
import dev.vlamikx.anikanso.core.network.graphql.type.MediaType as ApiMediaType

/** Asks AniList, with the operations in `src/commonMain/graphql`. */
@Inject
internal class ApolloDiscoverRemoteDataSource(private val client: ApolloClient) : DiscoverRemoteDataSource {

    override suspend fun chart(chart: Chart, page: Int, showAdult: Boolean, lane: Lane): Result<CataloguePage> =
        fetch(chart.query(page, showAdult), lane) { it.toCataloguePage() }

    override suspend fun season(season: Season, page: Int, showAdult: Boolean, lane: Lane): Result<CataloguePage> =
        fetch(season.query(page, showAdult), lane) { it.toCataloguePage() }

    override suspend fun searchMedia(
        type: MediaType,
        query: String,
        page: Int,
        showAdult: Boolean,
        lane: Lane,
    ): Result<CataloguePage> {
        val search = MediaSearchQuery(
            page = page,
            search = query,
            type = type.toApi(),
            sort = listOf(MediaSort.SEARCH_MATCH),
            isAdult = adultFilter(showAdult),
        )
        return fetch(search, lane) { data ->
            val media = data.Page?.media?.map { it?.mediaCardFields }
            media?.toMediaPage(data.Page.pageInfo?.hasNextPage)
        }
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

    /**
     * Sends [query] and makes a page of the answer. A partial answer may leave out the page, for which [toPage] gives
     * null. That isn't the same as an empty one, which would replace what is already stored.
     */
    private suspend fun <D : Query.Data> fetch(
        query: Query<D>,
        lane: Lane,
        toPage: (D) -> CataloguePage?,
    ): Result<CataloguePage> = client.query(query).inLane(lane).executeForData().fold(
        onSuccess = { data -> toPage(data)?.let { Result.success(it) } ?: Result.failure(AppError.Unknown()) },
        onFailure = { Result.failure(it) },
    )
}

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

/** AniList gives every media when the filter is left out, and the adult ones alone when it is true. */
private fun adultFilter(showAdult: Boolean): Optional<Boolean?> =
    if (showAdult) Optional.absent() else Optional.present(false)
