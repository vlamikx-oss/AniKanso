// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.media.data

import androidx.paging.LoadState
import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.common.Cached
import dev.vlamikx.anikanso.core.common.Lane
import dev.vlamikx.anikanso.core.database.AppDatabase
import dev.vlamikx.anikanso.core.database.inMemoryAppDatabase
import dev.vlamikx.anikanso.core.model.CharacterRole
import dev.vlamikx.anikanso.core.model.MediaRelation
import dev.vlamikx.anikanso.core.model.PersonCard
import dev.vlamikx.anikanso.core.model.PersonKind
import dev.vlamikx.anikanso.core.model.PersonName
import dev.vlamikx.anikanso.core.model.StaffNameLanguage
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.core.model.VoiceActorLanguage
import dev.vlamikx.anikanso.core.testing.PagedList
import dev.vlamikx.anikanso.core.testing.TestDispatcherProvider
import dev.vlamikx.anikanso.core.testing.showPaged
import dev.vlamikx.anikanso.core.testing.testClock
import dev.vlamikx.anikanso.feature.media.data.ScriptedMediaRemoteDataSource.Call
import dev.vlamikx.anikanso.feature.media.domain.MediaCharacter
import dev.vlamikx.anikanso.feature.media.domain.MediaListContext
import dev.vlamikx.anikanso.feature.media.domain.MediaListItem
import dev.vlamikx.anikanso.feature.media.domain.MediaListKind
import dev.vlamikx.anikanso.feature.media.domain.MediaStaff
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestResult
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

/** The whole lists of a title, on real Room and the virtual clock. */
class MediaListRepositoryTest {

    @Test
    fun aListOpensOnWhatThePageStoredAndGoesOnWithItsOwnConnection() = runListTest {
        visitPage()
        val later = remote.enqueueLateList()

        show(MediaListKind.CHARACTERS) {
            assertEquals((0..24).toList(), items.map { it.position })
            assertEquals(MediaListItem.Character(0, MediaCharacter(character(0), MAIN, voiceActor)), items.first())
            assertIs<LoadState.Loading>(loadStates.append)

            later.complete(Result.success(FetchedPage(characters(25..29), hasNextPage = false)))
            runUntilIdle()

            assertEquals((0..29).toList(), items.map { (it as MediaListItem.Character).character.character.id })
            assertEquals(true, loadStates.append.endOfPaginationReached)
        }

        // The first page came with the page of the title.
        assertEquals(listOf<Call>(Call.Characters(card.id, JAPANESE, page = 2, Lane.Now)), remote.calls.drop(1))
    }

    @Test
    fun theOtherListsGoOnWithTheirOwnConnectionsToo() = runListTest {
        visitPage()

        remote.enqueueList(Result.success(FetchedPage(listOf(FetchedStaff(voiceActor, "Music")), hasNextPage = false)))
        show(MediaListKind.STAFF) {
            assertEquals(MediaListItem.Staff(25, MediaStaff(voiceActor, "Music")), items.last())
        }

        remote.enqueueList(Result.success(FetchedPage(recommended(125..125), hasNextPage = false)))
        show(MediaListKind.RECOMMENDATIONS) {
            assertEquals((100..125).toList(), items.map { (it as MediaListItem.Title).media.id })
            assertEquals(MediaListItem.Title(25, card.copy(id = 125), relation = null), items.last())
        }

        val expected =
            listOf<Call>(Call.Staff(card.id, page = 2, Lane.Now), Call.Recommendations(card.id, page = 2, Lane.Now))
        assertEquals(expected, remote.calls.drop(1))
    }

    @Test
    fun relationsAreAllThereAtOnce() = runListTest {
        val all = List(60) { FetchedRelation(card.copy(id = 200 + it), MediaRelation.OTHER, FetchedDate()) }
        // Someone opened a link to the list, so the page has stored nothing.
        remote.enqueueList(Result.success(FetchedPage(all, hasNextPage = false)))

        show(MediaListKind.RELATIONS) {
            repeat(5) {
                scrollToEnd()
                runUntilIdle()
            }
            assertEquals(60, items.size)
            assertEquals(MediaListItem.Title(0, card.copy(id = 200), MediaRelation.OTHER), items.first())
        }

        assertEquals(listOf<Call>(Call.Relations(card.id, Lane.Now)), remote.calls)
    }

    @Test
    fun aPageThatFailsLeavesTheListAndComesWithARetry() = runListTest {
        visitPage()

        remote.enqueueList(Result.failure(AppError.Network()))
        show(MediaListKind.CHARACTERS) {
            assertIs<AppError.Network>(assertIs<LoadState.Error>(loadStates.append).error)
            assertEquals(25, items.size)

            remote.enqueueList(Result.success(FetchedPage(characters(25..29), hasNextPage = false)))
            retry()
            runUntilIdle()
            assertEquals(30, items.size)
        }
    }

    @Test
    fun aRefreshStartsTheListAgainAndSaysHowItEnded() = runListTest {
        visitPage()
        val ends = mutableListOf<Throwable?>()
        val offline = AppError.Network()

        remote.enqueueList(Result.success(FetchedPage(emptyList<FetchedCharacter>(), hasNextPage = false)))
        show(MediaListKind.CHARACTERS, onRefreshed = { ends += it }) {
            remote.enqueueList(Result.failure(offline))
            refresh()
            runUntilIdle()
            assertEquals(25, items.size)

            remote.enqueueList(Result.success(FetchedPage(characters(40..41), hasNextPage = false)))
            refresh()
            runUntilIdle()
            assertEquals(listOf(40, 41), items.map { (it as MediaListItem.Character).character.character.id })
        }

        assertEquals(listOf<Throwable?>(offline, null), ends)
        assertEquals(Call.Characters(card.id, JAPANESE, page = 1, Lane.Now), remote.calls.last())
    }

    @Test
    fun aGuestSeesNoAdultRecommendation() = runListTest {
        val adult = FetchedRecommendation(card.copy(id = 7, isAdult = true), rating = 50)
        remote.enqueueList(Result.success(FetchedPage(listOf(adult) + recommended(8..9), hasNextPage = false)))

        show(MediaListKind.RECOMMENDATIONS) {
            assertEquals(listOf(8, 9), items.map { (it as MediaListItem.Title).media.id })
        }
    }

    @Test
    fun aListOpenedByALinkGetsToKnowItsTitleWithItsFirstPage() = runListTest {
        remote.enqueueList(Result.success(FetchedPage(characters(0..2), hasNextPage = false, owner = card)))

        show(MediaListKind.CHARACTERS) { assertEquals(3, items.size) }

        assertEquals(card, repository.listContext(card.id).first().media)
        assertEquals(1, remote.calls.size)
    }

    @Test
    fun theListOfAnAdultTitleOpenedByALinkIsHiddenFromAGuest() = runListTest {
        val adult = card.copy(isAdult = true)
        remote.enqueueList(Result.success(FetchedPage(characters(0..24), hasNextPage = true, owner = adult)))

        show(MediaListKind.CHARACTERS) { assertEquals(emptyList(), items) }
        assertEquals(true, repository.listContext(card.id).first().isHidden)

        // Now that it is known, nothing more is asked for.
        show(MediaListKind.STAFF) { assertEquals(emptyList(), items) }
        assertEquals(1, remote.calls.size)
    }

    @Test
    fun recommendationsThatStartWithHiddenOnesGoOnToTheFirstToShow() = runListTest {
        val hidden = List(25) { FetchedRecommendation(card.copy(id = 300 + it, isAdult = true), rating = 50) }
        remote.enqueueList(Result.success(FetchedPage(hidden, hasNextPage = true)))
        remote.enqueueList(Result.success(FetchedPage(recommended(8..9), hasNextPage = false)))

        show(MediaListKind.RECOMMENDATIONS) {
            assertEquals(listOf(8, 9), items.map { (it as MediaListItem.Title).media.id })
        }
    }

    @Test
    fun theContextIsTheTitleAndTheLanguages() = runListTest {
        val none = MediaListContext(null, TitleLanguage.ROMAJI, StaffNameLanguage.ROMAJI_WESTERN)
        assertEquals(none, repository.listContext(card.id).first())

        database.catalogueDao().upsert(media = listOf(card))
        assertEquals(none.copy(media = card), repository.listContext(card.id).first())

        // A Guest sees nothing of an adult title.
        database.catalogueDao().upsert(media = listOf(card.copy(isAdult = true)))
        assertEquals(none.copy(isHidden = true), repository.listContext(card.id).first())
    }

    private fun runListTest(test: suspend ListTest.() -> Unit): TestResult = runTest {
        val database = inMemoryAppDatabase(TestDispatcherProvider(StandardTestDispatcher(testScheduler)))
        val remote = ScriptedMediaRemoteDataSource(testClock())
        ListTest(this, database, remote, MediaRepositoryImpl(remote, database, testClock())).test()
        database.close()
    }

    private class ListTest(
        val scope: TestScope,
        val database: AppDatabase,
        val remote: ScriptedMediaRemoteDataSource,
        val repository: MediaRepositoryImpl,
    ) {
        /** Scrolls down on the page of the title, which stores the first page of each list. */
        suspend fun visitPage() {
            database.catalogueDao().upsert(media = listOf(card))
            val staff = List(25) { FetchedStaff(voiceActor, "Role $it") }
            remote.enqueueSections(
                Result.success(
                    FetchedSections(
                        characters = FetchedPage(characters(0..24), hasNextPage = true),
                        staff = FetchedPage(staff, hasNextPage = true),
                        relations = emptyList(),
                        recommendations = FetchedPage(recommended(100..124), hasNextPage = true),
                        stats = StoredStats(),
                    ),
                ),
            )
            repository.sections(card.id, JAPANESE).first { it is Cached.Content && !it.refreshing }
        }

        suspend fun show(
            kind: MediaListKind,
            onRefreshed: (Throwable?) -> Unit = {},
            test: suspend PagedList<MediaListItem>.() -> Unit,
        ) = scope.showPaged(repository.list(card.id, kind, JAPANESE, onRefreshed)) {
            runUntilIdle()
            test()
        }
    }
}

private val JAPANESE = VoiceActorLanguage.JAPANESE
private val MAIN = CharacterRole.MAIN
private val voiceActor = PersonCard(PersonKind.STAFF, 5, PersonName(first = "Yui"))

private fun character(id: Int) = PersonCard(PersonKind.CHARACTER, id, PersonName(first = "Someone $id"))

private fun characters(ids: IntRange) = ids.map { FetchedCharacter(character(it), MAIN, voiceActor) }

private fun recommended(ids: IntRange) = ids.map { FetchedRecommendation(card.copy(id = it), rating = 1_000 - it) }
