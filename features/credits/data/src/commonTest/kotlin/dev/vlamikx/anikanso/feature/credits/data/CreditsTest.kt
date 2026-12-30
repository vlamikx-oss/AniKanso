// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.credits.data

import androidx.paging.PagingData
import dev.vlamikx.anikanso.core.database.AppDatabase
import dev.vlamikx.anikanso.core.database.inMemoryAppDatabase
import dev.vlamikx.anikanso.core.model.PersonKind
import dev.vlamikx.anikanso.core.testing.PagedList
import dev.vlamikx.anikanso.core.testing.TestDispatcherProvider
import dev.vlamikx.anikanso.core.testing.showPaged
import dev.vlamikx.anikanso.core.testing.testClock
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestResult
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest

/** The repository on real Room and the virtual clock. */
internal fun runCreditsTest(test: suspend CreditsTest.() -> Unit): TestResult = runTest {
    withCredits(StandardTestDispatcher(testScheduler), test)
}

/** As [runCreditsTest], with the database on [dispatcher]. */
internal suspend fun TestScope.withCredits(dispatcher: CoroutineDispatcher, test: suspend CreditsTest.() -> Unit) {
    val dispatchers = TestDispatcherProvider(dispatcher)
    val database = inMemoryAppDatabase(dispatchers)
    val clock = testClock()
    val remote = ScriptedCreditsRemoteDataSource(clock)
    CreditsTest(this, database, remote, CreditsRepositoryImpl(remote, database, clock, dispatchers)).test()
    database.close()
}

internal class CreditsTest(
    val scope: TestScope,
    val database: AppDatabase,
    val remote: ScriptedCreditsRemoteDataSource,
    val repository: CreditsRepositoryImpl,
) {
    /** Opens the page of [fetched] once it is due, and stays until all of it is there. */
    suspend fun visit(kind: PersonKind, fetched: FetchedPerson) {
        remote.enqueuePerson(Result.success(fetched))
        val calls = remote.calls.size
        repository.person(kind, fetched.card.id, JAPANESE).first { it.whole == Loaded && remote.calls.size > calls }
    }

    suspend fun <T : Any> show(list: Flow<PagingData<T>>, test: suspend PagedList<T>.() -> Unit) =
        scope.showPaged(list) {
            runUntilIdle()
            test()
        }
}
