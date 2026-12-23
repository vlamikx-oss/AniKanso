// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.auth.data

import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.common.Lane
import dev.vlamikx.anikanso.core.database.AppDatabase
import dev.vlamikx.anikanso.core.database.ViewerEntity
import dev.vlamikx.anikanso.core.model.ScoreFormat
import dev.vlamikx.anikanso.core.model.StaffNameLanguage
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.core.testing.TestStart
import dev.vlamikx.anikanso.core.testing.testClock
import dev.vlamikx.anikanso.feature.auth.api.ViewerOption
import dev.vlamikx.anikanso.feature.auth.data.ScriptedViewerRemoteDataSource.Call
import dev.vlamikx.anikanso.feature.auth.data.ScriptedViewerRemoteDataSource.Companion.RefusedToken
import dev.vlamikx.anikanso.feature.auth.data.ScriptedViewerRemoteDataSource.Companion.RejectedEdit
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestResult
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

/** Changing a Viewer option, on real Room (ADR-0078). */
@OptIn(ExperimentalCoroutinesApi::class) // Moving the virtual time.
class ViewerOptionsImplTest {

    private val stored = viewer(id = 7)

    @Test
    fun aChangeIsSentInTheNowLaneAndThenStoredInTheViewersRow() = runOptionsTest {
        val changes = mapOf(
            ViewerOption.Titles(TitleLanguage.NATIVE) to stored.copy(titleLanguage = TitleLanguage.NATIVE),
            ViewerOption.Names(StaffNameLanguage.NATIVE) to stored.copy(staffNameLanguage = StaffNameLanguage.NATIVE),
            ViewerOption.Scores(ScoreFormat.POINT_5) to stored.copy(scoreFormat = ScoreFormat.POINT_5),
            ViewerOption.AdultContent(shown = true) to stored.copy(displayAdultContent = true),
        )
        for ((option, changed) in changes) {
            database.viewerWriteDao().replace(stored)
            remote.enqueueUpdate(Result.success(7))

            options.update(option).getOrThrow()

            assertEquals(Call.Update(option, Lane.Now, TestStart), remote.calls.last())
            assertEquals(changed, row())
        }
        assertEquals(changes.size, remote.calls.size)
    }

    @Test
    fun aFailureChangesNothingAndIsNotTriedAgain() = runOptionsTest {
        for (failure in listOf(AppError.Network(), RefusedToken, RejectedEdit)) {
            remote.enqueueUpdate(Result.failure(failure))

            assertEquals(failure, options.update(ViewerOption.AdultContent(shown = true)).exceptionOrNull())
            assertEquals(stored, row())
        }
        assertEquals(3, remote.calls.size)
    }

    @Test
    fun aChangeForAViewerWhoIsNoLongerHereIsNotStored() = runOptionsTest {
        remote.enqueueUpdate(Result.success(8))

        options.update(ViewerOption.AdultContent(shown = true)).getOrThrow()

        assertEquals(stored, row())
    }

    @Test
    fun changesGoOneAfterTheOtherSoTheLastOneStays() = runOptionsTest {
        val first = remote.enqueueLateUpdate()
        remote.enqueueUpdate(Result.success(7))

        scope.launch { options.update(ViewerOption.Scores(ScoreFormat.POINT_3)) }
        scope.launch { options.update(ViewerOption.Scores(ScoreFormat.POINT_5)) }
        scope.runCurrent()
        assertEquals(1, remote.calls.size)

        first.complete(Result.success(7))
        scope.advanceUntilIdle()

        assertEquals(2, remote.calls.size)
        assertEquals(ScoreFormat.POINT_5, row()?.scoreFormat)
    }

    @Test
    fun aChangeIsStoredEvenWhenWhoeverAskedIsGone() = runOptionsTest {
        val answer = remote.enqueueLateUpdate()
        val screen = scope.launch { options.update(ViewerOption.AdultContent(shown = true)) }
        scope.runCurrent()

        screen.cancel()
        answer.complete(Result.success(7))
        screen.join()

        assertEquals(true, row()?.displayAdultContent)
    }

    private class Fixture(
        val scope: TestScope,
        val remote: ScriptedViewerRemoteDataSource,
        val database: AppDatabase,
        val options: ViewerOptionsImpl,
    ) {
        suspend fun row(): ViewerEntity? = database.viewerDao().viewer().first()
    }

    private fun runOptionsTest(test: suspend Fixture.() -> Unit): TestResult = runTest {
        val remote = ScriptedViewerRemoteDataSource(testClock())
        withDatabase { database ->
            database.viewerWriteDao().replace(stored)
            Fixture(this, remote, database, ViewerOptionsImpl(remote, database, SavedOptions())).test()
        }
    }
}
