// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.credits.data

import androidx.paging.PagingData
import androidx.paging.PagingSource
import androidx.paging.map
import dev.vlamikx.anikanso.core.common.DispatcherProvider
import dev.vlamikx.anikanso.core.database.AppDatabase
import dev.vlamikx.anikanso.core.database.CacheTtl
import dev.vlamikx.anikanso.core.database.CatalogueList
import dev.vlamikx.anikanso.core.database.CataloguePage
import dev.vlamikx.anikanso.core.database.FetchedPageParts
import dev.vlamikx.anikanso.core.database.NESTED_PAGE_SIZE
import dev.vlamikx.anikanso.core.database.PagedListDao
import dev.vlamikx.anikanso.core.database.SnapshotWithLists
import dev.vlamikx.anikanso.core.database.mayHaveItems
import dev.vlamikx.anikanso.core.database.optionValues
import dev.vlamikx.anikanso.core.database.pagedListLabel
import dev.vlamikx.anikanso.core.database.pagesByAdult
import dev.vlamikx.anikanso.core.database.pagesOnceStored
import dev.vlamikx.anikanso.core.database.toCard
import dev.vlamikx.anikanso.core.model.PersonKind
import dev.vlamikx.anikanso.core.model.VoiceActorLanguage
import dev.vlamikx.anikanso.feature.credits.domain.CreditsRepository
import dev.vlamikx.anikanso.feature.credits.domain.PersonMedia
import dev.vlamikx.anikanso.feature.credits.domain.PersonPage
import dev.vlamikx.anikanso.feature.credits.domain.PlayedCharacter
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
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlin.time.Clock

/** The pages, each a snapshot and the paged lists of the Catalogue that one request to [remote] fills. */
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
    override fun person(
        kind: PersonKind,
        id: Int,
        voiceActors: VoiceActorLanguage,
        refresh: Boolean,
    ): Flow<PersonPage> = flow {
        // A refresh is asked for once, and not again each time adult content is turned on or off.
        var force = refresh
        val stored = showAdult.flatMapLatest { showAdult ->
            val media = mediaLabel(kind, id, showAdult, voiceActors)
            val characters = charactersLabel(id, showAdult).takeIf { kind == PersonKind.STAFF }
            val page = snapshot(kind, id).state(listOfNotNull(media, characters), force.also { force = false }) {
                remote.person(kind, id, voiceActors).map { fetched ->
                    val lists = mapOf(media to fetched.media.toMediaPage(kind)) +
                        listOfNotNull(characters).associateWith { fetched.characters.toCharacterPage(showAdult) }
                    FetchedPageParts(fetched.info, lists, listOf(fetched.card))
                }
            }
            val card = database.catalogueDao().person(kind, id).map { it?.toCard() }
            val hasCharacters = characters?.let { database.mayHaveItems(it) } ?: flowOf(false)
            // Asked after each reading of the page: readings at once may show a page before its name or its characters.
            page.flatMapLatest { read -> combine(card, hasCharacters) { person, has -> Triple(read, person, has) } }
        }
        emitAll(
            combine(stored, database.viewerDao().optionValues()) { (page, person, hasCharacters), options ->
                PersonPage(
                    person = person,
                    info = page.value?.toInfo(),
                    whole = page.whole,
                    nameLanguage = options.staffNameLanguage,
                    titleLanguage = options.titleLanguage,
                    hasCharacters = hasCharacters,
                )
            }.distinctUntilChanged(),
        )
    }

    override fun media(kind: PersonKind, id: Int, voiceActors: VoiceActorLanguage): Flow<PagingData<PersonMedia>> =
        pagesByAdult(showAdult) { showAdult ->
            val label = mediaLabel(kind, id, showAdult, voiceActors)
            restOf(label, { media(label, showAdult) }) { page ->
                remote.media(kind, id, voiceActors, page).map { it.toMediaPage(kind) }
            }.map { page -> page.map { it.toPersonMedia(kind) } }
        }

    override fun characters(staffId: Int): Flow<PagingData<PlayedCharacter>> = pagesByAdult(showAdult) { showAdult ->
        val label = charactersLabel(staffId, showAdult)
        restOf(label, { people(label) }) { page ->
            remote.staffCharacters(staffId, page).map { it.toCharacterPage(showAdult) }
        }.map { page -> page.map { it.toPlayedCharacter() } }
    }

    private fun snapshot(kind: PersonKind, id: Int) = SnapshotWithLists(
        key = "${kind.label}:$id",
        serializer = StoredPerson.serializer(),
        ttl = CacheTtl.CreditPages,
        database = database,
        clock = clock,
        dispatchers = dispatchers,
    )

    /** The list called [label], whose first page came with its person, as [read] from the device. */
    private fun <T : Any> restOf(
        label: String,
        read: PagedListDao.() -> PagingSource<Int, T>,
        fetch: suspend (page: Int) -> Result<CataloguePage>,
    ): Flow<PagingData<T>> = CatalogueList(
        label = label,
        ttl = CacheTtl.CreditPages,
        database = database,
        clock = clock,
        pageSize = NESTED_PAGE_SIZE,
        startsStored = true,
        fetch = fetch,
    ).pagesOnceStored { database.pagedListDao().read() }
}

private suspend fun CreditsRemoteDataSource.person(
    kind: PersonKind,
    id: Int,
    voiceActors: VoiceActorLanguage,
): Result<FetchedPerson> = when (kind) {
    PersonKind.CHARACTER -> character(id, voiceActors)
    PersonKind.STAFF -> staff(id)
    PersonKind.STUDIO -> studio(id)
}

private suspend fun CreditsRemoteDataSource.media(
    kind: PersonKind,
    id: Int,
    voiceActors: VoiceActorLanguage,
    page: Int,
): Result<FetchedPage<FetchedMedia>> = when (kind) {
    PersonKind.CHARACTER -> characterMedia(id, voiceActors, page)
    PersonKind.STAFF -> staffMedia(id, page)
    PersonKind.STUDIO -> studioMedia(id, page)
}

/** What the names of its snapshot and its lists start with. */
private val PersonKind.label: String
    get() = when (this) {
        PersonKind.CHARACTER -> "character"
        PersonKind.STAFF -> "staff"
        PersonKind.STUDIO -> "studio"
    }

private fun mediaLabel(kind: PersonKind, id: Int, showAdult: Boolean, voiceActors: VoiceActorLanguage): String =
    pagedListLabel(
        base = "${kind.label}:$id:media",
        showAdult,
        voiceActors = voiceActors.takeIf { kind == PersonKind.CHARACTER },
    )

private fun charactersLabel(staffId: Int, showAdult: Boolean): String =
    pagedListLabel("staff:$staffId:characters", showAdult)
