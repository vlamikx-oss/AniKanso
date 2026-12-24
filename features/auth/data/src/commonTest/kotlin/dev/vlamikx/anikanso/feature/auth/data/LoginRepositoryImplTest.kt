// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.auth.data

import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.common.BuildInfo
import dev.vlamikx.anikanso.core.common.Lane
import dev.vlamikx.anikanso.core.database.AppDatabase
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
import kotlinx.coroutines.flow.first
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
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours

/** A login, from the token to the Session (ADR-0069), on real Room and the session file. */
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
                Setup(LoginRepositoryImpl(buildInfo, remote, store, database, testClock()), remote, database, store)
                    .test()
            }
        }
    }

    @Test
    fun aGuestBecomesTheViewerOfTheToken() = loginTest {
        remote.enqueueViewer(Result.success(viewer(id = 7)))

        repository.logIn(token.value).getOrThrow()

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

        repository.logIn(token.value).getOrThrow()

        assertEquals(SessionState.LoggedIn(7), store.state.value)
        assertEquals("Renamed", database.viewerDao().viewer().first()?.name)
        assertNotNull(database.catalogueDao().media(adultMedia.id, showAdult = true).first(), "nothing was wiped")
    }

    @Test
    fun anotherViewerGetsNothingOfTheLapsedOnes() = loginTest(storedViewerId = 8) {
        database.catalogueDao().upsert(media = listOf(adultMedia))
        remote.enqueueViewer(Result.success(viewer(id = 7)))

        repository.logIn(token.value).getOrThrow()

        assertEquals(SessionState.LoggedIn(7), store.state.value)
        assertEquals(7, database.viewerDao().id())
        assertNull(database.catalogueDao().media(adultMedia.id, showAdult = true).first())
    }

    @Test
    fun aFailedCheckChangesNothing() = loginTest(storedViewerId = 8) {
        for (failure in listOf(AppError.Network(), AppError.NotAnswering(), RefusedToken)) {
            remote.enqueueViewer(Result.failure(failure))

            assertEquals(failure, repository.logIn(token.value).exceptionOrNull())
        }
        remote.enqueueViewer(Result.success(viewer(id = 9)))
        assertIs<AppError.Unknown>(repository.logIn(token.value).exceptionOrNull(), "AniList names someone else")

        assertEquals(SessionState.Lapsed(8), store.state.value)
        assertEquals(8, database.viewerDao().id())
        assertNull(store.current())
    }

    @Test
    fun aTokenThatCannotBeGoodIsNotSent() = loginTest {
        val expired = token(viewerId = 7, expiresAt = TestStart - 1.hours)
        for (bad in listOf("not a JWT", expired.value)) {
            assertIs<AppError.TokenRefused>(repository.logIn(bad).exceptionOrNull(), bad)
        }

        assertEquals(emptyList(), remote.calls)
        assertEquals(SessionState.Guest, store.state.value)
    }

    @Test
    fun aLockedKeyringStopsALoginBeforeItDeletesAnything() =
        loginTest(storedViewerId = 8, keyring = FakeKeyring(FakeKeyring.Condition.Locked)) {
            remote.enqueueViewer(Result.success(viewer(id = 7)))

            assertIs<AppError.KeyringLocked>(repository.logIn(token.value).exceptionOrNull())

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
