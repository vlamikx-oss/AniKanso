// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.credits.data

import androidx.paging.PagingData
import androidx.paging.map
import dev.vlamikx.anikanso.core.common.DispatcherProvider
import dev.vlamikx.anikanso.core.database.AppDatabase
import dev.vlamikx.anikanso.core.database.CacheTtl
import dev.vlamikx.anikanso.core.database.CatalogueItem
import dev.vlamikx.anikanso.core.database.CatalogueList
import dev.vlamikx.anikanso.core.database.CataloguePage
import dev.vlamikx.anikanso.core.database.CharacterEdge
import dev.vlamikx.anikanso.core.database.FetchedPageParts
import dev.vlamikx.anikanso.core.database.NESTED_PAGE_SIZE
import dev.vlamikx.anikanso.core.database.PagedMedia
import dev.vlamikx.anikanso.core.database.SnapshotWithLists
import dev.vlamikx.anikanso.core.database.edge
import dev.vlamikx.anikanso.core.database.edgeToJson
import dev.vlamikx.anikanso.core.database.optionValues
import dev.vlamikx.anikanso.core.database.pagedListLabel
import dev.vlamikx.anikanso.core.database.pagesByAdult
import dev.vlamikx.anikanso.core.database.pagesOnceStored
import dev.vlamikx.anikanso.core.database.toCard
import dev.vlamikx.anikanso.core.database.toStoredVoiceActor
import dev.vlamikx.anikanso.core.model.PersonKind
import dev.vlamikx.anikanso.core.model.VoiceActorLanguage
import dev.vlamikx.anikanso.feature.credits.domain.CharacterMedia
import dev.vlamikx.anikanso.feature.credits.domain.CharacterPage
import dev.vlamikx.anikanso.feature.credits.domain.CreditsRepository
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlin.time.Clock

/** The pages, each a snapshot and a paged list of the Catalogue that one request to [remote] fills. */
@ContributesBinding(AppScope::class)
@Inject
internal class CreditsRepositoryImpl(
    private val remote: CreditsRemoteDataSource,
    private val database: AppDatabase,
    private val clock: Clock,
    private val dispatchers: DispatcherProvider,
) : CreditsRepository {

    private val showAdult: Flow<Boolean>
        get() = database.viewerDao().optionValues().map { it.displayAdultContent }.distinctUntilChanged()

    @OptIn(ExperimentalCoroutinesApi::class) // `flatMapLatest`.
    override fun character(
        characterId: Int,
        voiceActors: VoiceActorLanguage,
        refresh: Boolean,
    ): Flow<CharacterPage> = flow {
        // A refresh is asked for once, and not again each time adult content is turned on or off.
        var force = refresh
        val stored = showAdult.flatMapLatest { showAdult ->
            val label = mediaLabel(characterId, showAdult, voiceActors)
            SnapshotWithLists(
                key = "character:$characterId",
                serializer = StoredCharacter.serializer(),
                ttl = CacheTtl.CreditPages,
                database = database,
                clock = clock,
                dispatchers = dispatchers,
            ).state(listOf(label), force.also { force = false }) {
                remote.character(characterId, voiceActors).map { fetched ->
                    FetchedPageParts(fetched.info, mapOf(label to fetched.media.toPage()), listOf(fetched.card))
                }
            }
        }
        val card = database.catalogueDao().person(PersonKind.CHARACTER, characterId).map { it?.toCard() }
        emitAll(
            combine(card, stored, database.viewerDao().optionValues()) { character, page, options ->
                CharacterPage(
                    character = character,
                    info = page.value?.toInfo(),
                    whole = page.whole,
                    nameLanguage = options.staffNameLanguage,
                    titleLanguage = options.titleLanguage,
                )
            }.distinctUntilChanged(),
        )
    }

    override fun characterMedia(characterId: Int, voiceActors: VoiceActorLanguage): Flow<PagingData<CharacterMedia>> =
        pagesByAdult(showAdult) { showAdult ->
            val label = mediaLabel(characterId, showAdult, voiceActors)
            CatalogueList(
                label = label,
                ttl = CacheTtl.CreditPages,
                database = database,
                clock = clock,
                pageSize = NESTED_PAGE_SIZE,
                startsStored = true,
            ) { page -> remote.characterMedia(characterId, voiceActors, page).map { it.toPage() } }
                .pagesOnceStored { database.pagedListDao().media(label, showAdult) }
                .map { page -> page.map { it.toCharacterMedia() } }
        }
}

private fun mediaLabel(characterId: Int, showAdult: Boolean, voiceActors: VoiceActorLanguage): String =
    pagedListLabel("character:$characterId:media", showAdult, voiceActors = voiceActors)

private fun FetchedMediaPage.toPage() = CataloguePage(
    items = items.map {
        val edge = CharacterEdge(it.role, it.voiceActor?.toStoredVoiceActor())
        CatalogueItem.Media(it.card, edgeToJson(CharacterEdge.serializer(), edge))
    },
    hasNextPage = hasNextPage,
)

private fun PagedMedia.toCharacterMedia(): CharacterMedia {
    val item = CatalogueItem.Media(media.toCard(), edge)
    val edge = item.edge(CharacterEdge.serializer())
    return CharacterMedia(position, item.card, edge?.role, edge?.voiceActor?.toCard())
}
