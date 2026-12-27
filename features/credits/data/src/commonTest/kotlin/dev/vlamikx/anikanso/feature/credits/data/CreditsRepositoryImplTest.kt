// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.credits.data

import androidx.paging.LoadState
import app.cash.turbine.TurbineTestContext
import app.cash.turbine.test
import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.common.Cached
import dev.vlamikx.anikanso.core.common.Lane
import dev.vlamikx.anikanso.core.database.AppDatabase
import dev.vlamikx.anikanso.core.database.inMemoryAppDatabase
import dev.vlamikx.anikanso.core.model.CharacterRole
import dev.vlamikx.anikanso.core.model.MediaCard
import dev.vlamikx.anikanso.core.model.MediaCover
import dev.vlamikx.anikanso.core.model.MediaTitle
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.PersonCard
import dev.vlamikx.anikanso.core.model.PersonDate
import dev.vlamikx.anikanso.core.model.PersonImage
import dev.vlamikx.anikanso.core.model.PersonKind
import dev.vlamikx.anikanso.core.model.PersonName
import dev.vlamikx.anikanso.core.model.StaffNameLanguage
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.core.model.VoiceActorLanguage
import dev.vlamikx.anikanso.core.testing.PagedList
import dev.vlamikx.anikanso.core.testing.TestDispatcherProvider
import dev.vlamikx.anikanso.core.testing.TestStart
import dev.vlamikx.anikanso.core.testing.showPaged
import dev.vlamikx.anikanso.core.testing.testClock
import dev.vlamikx.anikanso.feature.credits.data.ScriptedCreditsRemoteDataSource.Call
import dev.vlamikx.anikanso.feature.credits.domain.CharacterInfo
import dev.vlamikx.anikanso.feature.credits.domain.CharacterMedia
import dev.vlamikx.anikanso.feature.credits.domain.CharacterPage
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestResult
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertSame
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.milliseconds

/** The page of a character, on real Room and the virtual clock. */
@OptIn(ExperimentalCoroutinesApi::class) // Moving the virtual time.
class CreditsRepositoryImplTest {

    @Test
    fun oneRequestBringsTheInfoAndTheFirstTitles() = runCreditsTest {
        val answer = remote.enqueueLateCharacter()

        repository.character(character.id, JAPANESE).test {
            assertEquals(page(character = null, info = null, Cached.Loading), awaitItem())

            answer.complete(Result.success(fetched(titles(0..24), hasNextPage = true)))
            assertEquals(page(character, info, Loaded), awaitUntilLoaded())
        }
        assertEquals(listOf<Call>(Call.Character(character.id, JAPANESE, Lane.Now, TestStart)), remote.calls)
    }

    @Test
    fun theCardOfAListShowsBeforeTheRest() = runCreditsTest {
        database.catalogueDao().upsert(people = listOf(character))
        remote.enqueueLateCharacter()

        val first = repository.character(character.id, JAPANESE).first()

        assertEquals(page(character, info = null, Cached.Loading), first)
    }

    @Test
    fun aVisitAsksAgainAfterAWeek() = runCreditsTest {
        visit()
        scope.advanceTimeBy(7.days - 1.milliseconds)
        repository.character(character.id, JAPANESE).first { it.whole == Loaded }
        assertEquals(1, remote.calls.size)

        scope.advanceTimeBy(1.milliseconds)
        visit()
        assertEquals(2, remote.calls.size)
    }

    @Test
    fun aRefreshAsksAtOnceAndAFailedOneKeepsThePage() = runCreditsTest {
        visit()
        val offline = AppError.Network()
        remote.enqueueCharacter(Result.failure(offline))

        val after = repository.character(character.id, JAPANESE, refresh = true)
            .first { (it.whole as? Cached.Content)?.failure != null }

        assertEquals(page(character, info, Cached.Content(Unit, refreshing = false, offline)), after)
    }

    @Test
    fun givesEveryFailureOnAsItIs() = runCreditsTest {
        for (failure in listOf(RefusedToken, EntryDeletedElsewhere, RejectedEdit, AppError.NotFound())) {
            remote.enqueueCharacter(Result.failure(failure))
            val failed = repository.character(character.id, JAPANESE).first { it.whole is Cached.Failed }
            assertSame<Throwable>(failure, assertIs<Cached.Failed>(failed.whole).failure)
        }
    }

    @Test
    fun voiceActorsOfAnotherLanguageAreAnotherListUnderTheSameInfo() = runCreditsTest {
        visit()
        remote.enqueueLateCharacter()

        val english = repository.character(character.id, VoiceActorLanguage.ENGLISH).first()

        assertEquals(page(character, info, Cached.Loading), english)
        assertEquals(
            Call.Character(character.id, VoiceActorLanguage.ENGLISH, Lane.Now, TestStart),
            remote.calls.last(),
        )
    }

    @Test
    fun theTitlesComeWithTheRoleAndTheVoiceActorAndGoOnWithTheirOwnConnection() = runCreditsTest {
        visit(titles(0..24), hasNextPage = true)
        remote.enqueueMedia(Result.success(FetchedMediaPage(titles(25..29), hasNextPage = false)))

        showMedia {
            assertEquals((0..29).toList(), items.map { it.media.id })
            assertEquals(CharacterMedia(0, title(0), CharacterRole.MAIN, voiceActor), items.first())
        }
        assertEquals(listOf<Call>(Call.Media(character.id, JAPANESE, page = 2, Lane.Now)), remote.calls.drop(1))
    }

    @Test
    fun aLaterPageThatFailsLeavesTheListAndComesWithARetry() = runCreditsTest {
        visit(titles(0..24), hasNextPage = true)
        remote.enqueueMedia(Result.failure(AppError.Network()))

        showMedia {
            assertIs<AppError.Network>(assertIs<LoadState.Error>(loadStates.append).error)
            assertEquals(25, items.size)

            remote.enqueueMedia(Result.success(FetchedMediaPage(titles(25..29), hasNextPage = false)))
            retry()
            runUntilIdle()
            assertEquals(30, items.size)
        }
    }

    @Test
    fun aGuestSeesNoAdultTitle() = runCreditsTest {
        val adult = FetchedMedia(title(7).copy(isAdult = true), CharacterRole.MAIN, voiceActor = null)
        visit(listOf(adult) + titles(8..9))

        showMedia { assertEquals(listOf(8, 9), items.map { it.media.id }) }
    }

    /** The titles and the Info always come from one request, so the list never asks for its first page itself. */
    @Test
    fun aRefreshStartsTheTitlesAgain() = runCreditsTest {
        visit(titles(0..2))

        showMedia {
            assertEquals(3, items.size)

            remote.enqueueCharacter(Result.success(fetched(titles(40..41))))
            scope.advanceTimeBy(1.days)
            repository.character(character.id, JAPANESE, refresh = true).first { it.whole == Loaded }
            runUntilIdle()
            assertEquals(listOf(40, 41), items.map { it.media.id })
        }
        assertEquals(2, remote.calls.size)
    }

    private fun runCreditsTest(test: suspend CreditsTest.() -> Unit): TestResult = runTest {
        val dispatchers = TestDispatcherProvider(StandardTestDispatcher(testScheduler))
        val database = inMemoryAppDatabase(dispatchers)
        val clock = testClock()
        val remote = ScriptedCreditsRemoteDataSource(clock)
        CreditsTest(this, database, remote, CreditsRepositoryImpl(remote, database, clock, dispatchers)).test()
        database.close()
    }

    private class CreditsTest(
        val scope: TestScope,
        val database: AppDatabase,
        val remote: ScriptedCreditsRemoteDataSource,
        val repository: CreditsRepositoryImpl,
    ) {
        /** Opens the page once it is due, and stays until all of it is there. */
        suspend fun visit(titles: List<FetchedMedia> = titles(0..2), hasNextPage: Boolean = false) {
            remote.enqueueCharacter(Result.success(fetched(titles, hasNextPage)))
            val calls = remote.calls.size
            repository.character(character.id, JAPANESE).first { it.whole == Loaded && remote.calls.size > calls }
        }

        suspend fun showMedia(test: suspend PagedList<CharacterMedia>.() -> Unit) =
            scope.showPaged(repository.characterMedia(character.id, JAPANESE)) {
                runUntilIdle()
                test()
            }
    }
}

private val JAPANESE = VoiceActorLanguage.JAPANESE
private val Loaded = Cached.Content(Unit, refreshing = false)
private val RefusedToken = ScriptedCreditsRemoteDataSource.RefusedToken
private val EntryDeletedElsewhere = ScriptedCreditsRemoteDataSource.EntryDeletedElsewhere
private val RejectedEdit = ScriptedCreditsRemoteDataSource.RejectedEdit

private val character = PersonCard(PersonKind.CHARACTER, 1, PersonName("Mia", null, "Vale", "Mia Vale", "ミア"))
private val voiceActor = PersonCard(PersonKind.STAFF, 9, PersonName("Yui"), PersonImage("m", "l"))
private val info = CharacterInfo(listOf("Mi"), listOf("Moon"), 23, PersonDate(null, 6, 26), "17-19", "Female", "A", "d")

private fun page(character: PersonCard?, info: CharacterInfo?, whole: Cached<Unit>) =
    CharacterPage(character, info, whole, StaffNameLanguage.ROMAJI_WESTERN, TitleLanguage.ROMAJI)

private fun fetched(titles: List<FetchedMedia>, hasNextPage: Boolean = false) = FetchedCharacter(
    card = character,
    info = StoredCharacter(
        alternativeNames = listOf("Mi"),
        spoilerNames = listOf("Moon"),
        favourites = 23,
        birthMonth = 6,
        birthDay = 26,
        age = "17-19",
        gender = "Female",
        bloodType = "A",
        description = "d",
    ),
    media = FetchedMediaPage(titles, hasNextPage),
)

private fun titles(ids: IntRange) = ids.map { FetchedMedia(title(it), CharacterRole.MAIN, voiceActor) }

private fun title(id: Int) = MediaCard(
    id = id,
    type = MediaType.ANIME,
    format = null,
    status = null,
    isAdult = false,
    title = MediaTitle("Title $id", null, null),
    cover = MediaCover(null, null, null, null),
    episodes = null,
    chapters = null,
    volumes = null,
    startYear = null,
    weightedScore = null,
    genres = emptyList(),
    nextAiringEpisode = null,
)

/** The card and the Info are stored together and read one after the other, so either may show first. */
private suspend fun TurbineTestContext<CharacterPage>.awaitUntilLoaded(): CharacterPage {
    var page = awaitItem()
    while (page.whole != Loaded || page.character == null) page = awaitItem()
    return page
}
