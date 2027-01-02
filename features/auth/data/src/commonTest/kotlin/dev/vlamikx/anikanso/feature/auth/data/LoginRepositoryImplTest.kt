// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.auth.data

import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.common.BuildInfo
import dev.vlamikx.anikanso.core.common.Lane
import dev.vlamikx.anikanso.core.database.AppDatabase
import dev.vlamikx.anikanso.core.database.PendingEditEntity
import dev.vlamikx.anikanso.core.database.PendingField
import dev.vlamikx.anikanso.core.database.RemoteKeyEntity
import dev.vlamikx.anikanso.core.model.MediaCard
import dev.vlamikx.anikanso.core.model.MediaCover
import dev.vlamikx.anikanso.core.model.MediaTitle
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.SessionState
import dev.vlamikx.anikanso.core.testing.InMemorySessionFile
import dev.vlamikx.anikanso.core.testing.TestStart
import dev.vlamikx.anikanso.core.testing.testClock
import dev.vlamikx.anikanso.feature.auth.data.ScriptedViewerRemoteDataSource.Call
import dev.vlamikx.anikanso.feature.auth.data.ScriptedViewerRemoteDataSource.Companion.RefusedToken
import dev.vlamikx.anikanso.feature.auth.domain.OthersPendingEdits
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestResult
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.test.fail
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/** A login that has nothing to ask. */
private val NothingToLose: suspend (OthersPendingEdits) -> Unit = { fail("Asked about $it") }

/** A login, from the token to the Session, and a logout (ADR-0069), on real Room and the session file. */
class LoginRepositoryImplTest {

    private val file = InMemorySessionFile()
    private val token = token(viewerId = 7, expiresAt = TestStart + 365.days)
    private val pagedList =
        RemoteKeyEntity("trending", nextPage = 2, fetchedAt = TestStart, lastUsedAt = TestStart)

    /** Only a Viewer's device has it, so a logout's wipe deletes it. */
    private val adultMedia = MediaCard(
        id = 1,
        type = MediaType.ANIME,
        format = null,
        status = null,
        isAdult = true,
        title = MediaTitle(romaji = "Title", english = null, native = null),
        cover = MediaCover(medium = null, large = null, extraLarge = null, color = null),
        episodes = null,
        chapters = null,
        volumes = null,
        startYear = null,
        weightedScore = null,
        genres = emptyList(),
        nextAiringEpisode = null,
    )

    private class Setup(
        val repository: LoginRepositoryImpl,
        val remote: ScriptedViewerRemoteDataSource,
        val database: AppDatabase,
        val store: TokenStore,
        val work: RecordedWork,
        val sessionAfterRestart: suspend () -> SessionState,
    )

    /** Starts the app on [file], with [storedViewerId]'s data on the device if there is one, and a paged list. */
    private fun loginTest(
        storedViewerId: Int? = null,
        keyring: Keyring = NoKeyringExpected,
        test: suspend Setup.() -> Unit,
    ): TestResult = runTest {
        withDatabase { database ->
            storedViewerId?.let { database.viewerWriteDao().replace(viewer(it)) }
            database.remoteKeyDao().upsert(pagedList)
            withTokenStore(file, DatabaseViewer(database), keyring = keyring) { store ->
                store.awaitState()
                val remote = ScriptedViewerRemoteDataSource(testClock())
                val buildInfo = BuildInfo(
                    debug = false,
                    offlineSample = false,
                    aniListClientId = "59839",
                    versionName = "0.1.0",
                    versionCode = 1000,
                )
                val work = RecordedWork { store.state.value to database.viewerDao().id() }
                val repository = LoginRepositoryImpl(buildInfo, remote, store, database, { setOf(work) }, testClock())
                Setup(repository, remote, database, store, work) {
                    withTokenStore(file, DatabaseViewer(database), keyring = keyring) { it.awaitState() }
                }.test()
            }
        }
    }

    @Test
    fun aGuestBecomesTheViewerOfTheToken() = loginTest {
        remote.enqueueViewer(Result.success(viewer(id = 7)))

        repository.logIn(token.value, NothingToLose).getOrThrow()

        assertEquals<List<Call>>(listOf(Call.ViewerOf(token.value, Lane.Now, TestStart)), remote.calls)
        assertEquals(SessionState.LoggedIn(7), store.state.value)
        assertEquals(token.value, store.current())
        assertEquals(viewer(id = 7), database.viewerDao().viewer().first())
        assertNull(database.remoteKeyDao().remoteKey(pagedList.label), "a Guest's list lacks adult content")
    }

    @Test
    fun theSameViewerResumesALapsedSession() = loginTest(storedViewerId = 7) {
        assertEquals(SessionState.Lapsed(7), store.state.value)
        database.catalogueDao().upsert(media = listOf(adultMedia))
        remote.enqueueViewer(Result.success(viewer(id = 7).copy(name = "Renamed")))

        repository.logIn(token.value, NothingToLose).getOrThrow()

        assertEquals(SessionState.LoggedIn(7), store.state.value)
        assertEquals("Renamed", database.viewerDao().viewer().first()?.name)
        assertNotNull(database.catalogueDao().media(adultMedia.id, showAdult = true).first(), "nothing was wiped")
        assertEquals(
            listOf(RecordedWork.Call("prepareLogin", SessionState.Lapsed(7), storedViewerId = 7)),
            work.calls,
            "before anything can run for them",
        )
    }

    @Test
    fun anotherViewerGetsNothingOfTheLapsedOnes() = loginTest(storedViewerId = 8) {
        database.catalogueDao().upsert(media = listOf(adultMedia))
        remote.enqueueViewer(Result.success(viewer(id = 7)))

        repository.logIn(token.value, NothingToLose).getOrThrow()

        assertEquals(SessionState.LoggedIn(7), store.state.value)
        assertEquals(7, database.viewerDao().id())
        assertNull(database.catalogueDao().media(adultMedia.id, showAdult = true).first())
        assertEquals(
            listOf("cancelRunning", "stopScheduled", "clearShown", "prepareLogin"),
            work.calls.map { it.name },
        )
    }

    @Test
    fun anotherViewersOthersPendingEditsAreDeletedOnlyOnceTheUserAgrees() = loginTest(storedViewerId = 8) {
        database.libraryEditWriteDao().upsertPending(listOf(pendingEdit(mediaId = 1), pendingEdit(mediaId = 2)))
        remote.enqueueViewer(Result.success(viewer(id = 7)))
        val agrees = CompletableDeferred<Unit>()
        val asked = mutableListOf<OthersPendingEdits>()
        coroutineScope {
            val login = async {
                repository.logIn(token.value) {
                    asked += it
                    agrees.await()
                }
            }
            delay(1.minutes)
            assertEquals(listOf(OthersPendingEdits("Viewer 8", count = 2, "Viewer 7")), asked)
            assertEquals(2, database.libraryDao().pendingEdits().first().count)
            assertEquals(SessionState.Lapsed(8), store.state.value)

            agrees.complete(Unit)
            login.await().getOrThrow()
        }

        assertEquals(SessionState.LoggedIn(7), store.state.value)
        assertEquals(7, database.viewerDao().id())
        assertEquals(0, database.libraryDao().pendingEdits().first().count)
    }

    @Test
    fun whoeverDoesNotAgreeKeepsEverythingAndTheNewTokenIsDropped() = loginTest(storedViewerId = 8) {
        database.libraryEditWriteDao().upsertPending(listOf(pendingEdit(mediaId = 1)))
        remote.enqueueViewer(Result.success(viewer(id = 7)))
        coroutineScope {
            val login = launch { repository.logIn(token.value) { awaitCancellation() } }
            delay(1.minutes)
            login.cancelAndJoin()
        }

        assertEquals(SessionState.Lapsed(8), store.state.value)
        assertNull(store.current())
        assertEquals(8, database.viewerDao().id())
        assertEquals(1, database.libraryDao().pendingEdits().first().count)
        assertEquals(emptyList(), work.calls)
    }

    @Test
    fun theSameViewerKeepsTheirOthersPendingEditsUnasked() = loginTest(storedViewerId = 7) {
        database.libraryEditWriteDao().upsertPending(listOf(pendingEdit(mediaId = 1)))
        remote.enqueueViewer(Result.success(viewer(id = 7)))

        repository.logIn(token.value, NothingToLose).getOrThrow()

        assertEquals(1, database.libraryDao().pendingEdits().first().count)
    }

    // Logging out

    @Test
    fun aLogoutLeavesAGuestAndNothingOfTheirs() = loginTest {
        logInWithData()
        val sent = remote.calls.size

        repository.logOut()

        assertEquals(SessionState.Guest, store.state.value)
        assertNull(store.current())
        assertNull(database.viewerDao().id())
        assertEquals(0, database.libraryDao().pendingEdits().first().count)
        assertNull(database.catalogueDao().media(adultMedia.id, showAdult = true).first())
        assertNull(database.remoteKeyDao().remoteKey(pagedList.label))
        assertEquals(sent, remote.calls.size, "nothing is sent")
        // The next start reads the file again.
        assertEquals(SessionState.Guest, sessionAfterRestart())
    }

    @Test
    fun aLogoutEndsTheWorkBeforeItDeletesTheDataAndClearsWhatShowsAfterThat() = loginTest {
        logInWithData()

        repository.logOut()

        assertEquals(
            listOf(
                RecordedWork.Call("cancelRunning", SessionState.Guest, storedViewerId = 7),
                RecordedWork.Call("stopScheduled", SessionState.Guest, storedViewerId = 7),
                RecordedWork.Call("clearShown", SessionState.Guest, storedViewerId = null),
            ),
            work.calls,
        )
    }

    @Test
    fun workThatCannotBeEndedKeepsNothingFromBeingDeleted() = loginTest {
        logInWithData()
        work.failure = IllegalStateException("A bug")

        repository.logOut()

        assertEquals(listOf("cancelRunning", "stopScheduled", "clearShown"), work.calls.map { it.name })
        assertEquals(SessionState.Guest, sessionAfterRestart())
        assertNull(database.viewerDao().id())
    }

    @Test
    fun aLogoutDeletesTheTokenInTheKeyring() {
        val keyring = FakeKeyring()
        loginTest(keyring = keyring) {
            logInWithData()
            assertEquals(token.value, keyring.token)

            repository.logOut()

            assertNull(keyring.token)
        }
    }

    @Test
    fun aLapsedViewerCanLogOut() = loginTest(storedViewerId = 8) {
        repository.logOut()

        assertEquals(SessionState.Guest, store.state.value)
        assertNull(database.viewerDao().id())
    }

    /** The dialog that asked is gone as soon as the Session is a Guest's. */
    @Test
    fun aLogoutIsFinishedThoughItsCallerIsGone() = loginTest {
        logInWithData()
        work.takes = 1.minutes
        coroutineScope {
            val caller = launch { repository.logOut() }
            delay(1.seconds)
            caller.cancelAndJoin()
        }

        assertNull(database.viewerDao().id())
    }

    @Test
    fun aLoginDuringALogoutWaitsUntilEverythingIsDeleted() = loginTest {
        logInWithData()
        work.takes = 1.minutes
        remote.enqueueViewer(Result.success(viewer(id = 7)))
        coroutineScope {
            launch { repository.logOut() }
            delay(1.seconds)

            repository.logIn(token.value, NothingToLose).getOrThrow()
        }

        assertEquals(SessionState.LoggedIn(7), store.state.value)
        assertEquals(viewer(id = 7), database.viewerDao().viewer().first())
    }

    private suspend fun Setup.logInWithData() {
        remote.enqueueViewer(Result.success(viewer(id = 7)))
        repository.logIn(token.value, NothingToLose).getOrThrow()
        database.catalogueDao().upsert(media = listOf(adultMedia))
        database.libraryEditWriteDao().upsertPending(listOf(pendingEdit(mediaId = 1)))
        database.remoteKeyDao().upsert(pagedList)
        // The tests are about the logout.
        work.calls.clear()
    }

    private fun pendingEdit(mediaId: Int) =
        PendingEditEntity(mediaId, PendingField.PROGRESS, base = "3", value = "4", editedAt = TestStart)

    @Test
    fun aFailedCheckChangesNothing() = loginTest(storedViewerId = 8) {
        for (failure in listOf(AppError.Network(), AppError.NotAnswering(), RefusedToken)) {
            remote.enqueueViewer(Result.failure(failure))

            assertEquals(failure, repository.logIn(token.value, NothingToLose).exceptionOrNull())
        }
        remote.enqueueViewer(Result.success(viewer(id = 9)))
        assertIs<AppError.Unknown>(
            repository.logIn(token.value, NothingToLose).exceptionOrNull(),
            "AniList names someone else",
        )

        assertEquals(SessionState.Lapsed(8), store.state.value)
        assertEquals(8, database.viewerDao().id())
        assertNull(store.current())
    }

    @Test
    fun aTokenThatCannotBeGoodIsNotSent() = loginTest {
        val expired = token(viewerId = 7, expiresAt = TestStart - 1.hours)
        for (bad in listOf("not a JWT", expired.value)) {
            assertIs<AppError.TokenRefused>(repository.logIn(bad, NothingToLose).exceptionOrNull(), bad)
        }

        assertEquals(emptyList(), remote.calls)
        assertEquals(SessionState.Guest, store.state.value)
    }

    @Test
    fun aLockedKeyringStopsALoginBeforeItDeletesAnything() =
        loginTest(storedViewerId = 8, keyring = FakeKeyring(FakeKeyring.Condition.Locked)) {
            remote.enqueueViewer(Result.success(viewer(id = 7)))

            assertIs<AppError.KeyringLocked>(repository.logIn(token.value, NothingToLose).exceptionOrNull())

            assertEquals(SessionState.Lapsed(8), store.state.value)
            assertEquals(8, database.viewerDao().id())
        }

    @Test
    fun whatIsNoJwtIsNoToken() = loginTest {
        assertFalse(repository.isToken("not a JWT"))
        assertTrue(repository.isToken(token.value))
    }

    @Test
    fun eachRequestIsForThisBuildsClientAndHasItsOwnNonce() = loginTest {
        val first = repository.newRequest().url
        val second = repository.newRequest().url

        assertEquals("59839", first.substringAfter("client_id=").substringBefore('&'))
        assertNotEquals(first, second)
    }
}
