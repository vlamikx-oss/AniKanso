// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.discover.data

import com.apollographql.apollo.ApolloClient
import com.apollographql.apollo.api.Query
import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.common.Lane
import dev.vlamikx.anikanso.core.database.CatalogueItem
import dev.vlamikx.anikanso.core.database.CataloguePage
import dev.vlamikx.anikanso.core.model.Chart
import dev.vlamikx.anikanso.core.model.PersonCard
import dev.vlamikx.anikanso.core.model.PersonKind
import dev.vlamikx.anikanso.core.network.asViewer
import dev.vlamikx.anikanso.core.network.executeForData
import dev.vlamikx.anikanso.core.network.graphql.fragment.MediaCardFields
import dev.vlamikx.anikanso.core.network.inLane
import dev.vlamikx.anikanso.core.network.toMediaCard
import dev.vlamikx.anikanso.core.network.toPersonCard
import dev.vlamikx.anikanso.feature.discover.data.graphql.CharacterSearchQuery
import dev.vlamikx.anikanso.feature.discover.data.graphql.ChartPageQuery
import dev.vlamikx.anikanso.feature.discover.data.graphql.GenreCollectionQuery
import dev.vlamikx.anikanso.feature.discover.data.graphql.MediaTagCollectionQuery
import dev.vlamikx.anikanso.feature.discover.data.graphql.StaffSearchQuery
import dev.vlamikx.anikanso.feature.discover.data.graphql.StudioSearchQuery
import dev.zacsweers.metro.Inject

/** Asks AniList, with the operations in `src/commonMain/graphql`. */
@Inject
internal class ApolloDiscoverRemoteDataSource(private val client: ApolloClient) : DiscoverRemoteDataSource {

    override suspend fun chart(chart: Chart, page: Int, showAdult: Boolean, lane: Lane): Result<CataloguePage> =
        fetch(chart.query(page, showAdult), lane) { it.toCataloguePage() }

    override suspend fun season(list: SeasonList, page: Int, showAdult: Boolean, lane: Lane): Result<CataloguePage> =
        fetch(list.query(page, showAdult), lane) { it.toCataloguePage() }

    override suspend fun searchMedia(
        search: MediaSearch,
        page: Int,
        showAdult: Boolean,
        lane: Lane,
    ): Result<CataloguePage> {
        // A Guest would get an answer too, as if the filter wasn't there.
        val needsViewer = search.filters.library != null
        return fetch(search.query(page, showAdult), lane, needsViewer) { data ->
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

    override suspend fun genres(lane: Lane): Result<List<String>> =
        fetch(GenreCollectionQuery(), lane) { data -> data.GenreCollection?.filterNotNull()?.ifEmpty { null } }

    override suspend fun tags(lane: Lane): Result<List<StoredTag>> = fetch(MediaTagCollectionQuery(), lane) { data ->
        data.MediaTagCollection?.mapNotNull { it?.toStoredTag() }?.ifEmpty { null }
    }

    /**
     * Sends [query] and reads the answer. A partial answer may leave out what was asked for, for which [read] gives null.
     * That isn't the same as an empty page, which would replace what is already stored. One that
     * [needsViewer] isn't sent without the token.
     */
    private suspend fun <D : Query.Data, T : Any> fetch(
        query: Query<D>,
        lane: Lane,
        needsViewer: Boolean = false,
        read: (D) -> T?,
    ): Result<T> {
        val call = client.query(query).inLane(lane)
        return (if (needsViewer) call.asViewer() else call).executeForData().fold(
            onSuccess = { data -> read(data)?.let { Result.success(it) } ?: Result.failure(AppError.Unknown()) },
            onFailure = { Result.failure(it) },
        )
    }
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
