// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.auth.data

import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.common.Lane
import dev.vlamikx.anikanso.core.common.SyncContext
import dev.vlamikx.anikanso.core.common.SyncOutcome
import dev.vlamikx.anikanso.core.common.SyncOutcome.TemporaryFailure
import dev.vlamikx.anikanso.core.common.SyncOutcome.TemporaryFailure.Reason
import dev.vlamikx.anikanso.core.database.AppDatabase
import dev.vlamikx.anikanso.core.model.ScoreFormat
import dev.vlamikx.anikanso.core.testing.TestStart
import dev.vlamikx.anikanso.core.testing.testClock
import dev.vlamikx.anikanso.feature.auth.api.ViewerOption
import dev.vlamikx.anikanso.feature.auth.data.ScriptedViewerRemoteDataSource.Call
import dev.vlamikx.anikanso.feature.auth.data.ScriptedViewerRemoteDataSource.Companion.EntryDeletedElsewhere
import dev.vlamikx.anikanso.feature.auth.data.ScriptedViewerRemoteDataSource.Companion.RefusedToken
import dev.vlamikx.anikanso.feature.auth.data.ScriptedViewerRemoteDataSource.Companion.RejectedEdit
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestResult
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

class ViewerSyncStepTest {

    private val background =
        SyncContext(viewerId = 7, startedByPerson = false, firstAfterLogin = false, full = false)

    @Test
    fun storesTheViewerAndThenWhatTheyChanged() = runStepTest { step, remote, database ->
        val changed = viewer(id = 7).copy(name = "Renamed", displayAdultContent = true)
        remote.enqueueViewer(Result.success(viewer(id = 7)))
        remote.enqueueViewer(Result.success(changed))

        assertEquals(SyncOutcome.Done, step.run(background))
        assertEquals(viewer(id = 7), database.viewerDao().viewer().first())

        assertEquals(SyncOutcome.Done, step.run(background))
        assertEquals(changed, database.viewerDao().viewer().first())
    }

    @Test
    fun asksInTheLaneOfTheSync() = runStepTest { step, remote, _ ->
        repeat(3) { remote.enqueueViewer(Result.success(viewer(id = 7))) }

        step.run(background)
        step.run(background.copy(startedByPerson = true))
        step.run(background.copy(firstAfterLogin = true))

        assertEquals(listOf(Lane.Later, Lane.Now, Lane.Now).map { Call.Viewer(it, TestStart) }, remote.calls)
    }

    @Test
    fun aFailureKeepsTheStoredViewerAndSaysWhatItMeansForTheSync() = runStepTest { step, remote, database ->
        remote.enqueueViewer(Result.success(viewer(id = 7)))
        step.run(background)
        val outcomes = mapOf(
            AppError.Network() to TemporaryFailure(Reason.Offline),
            AppError.NotAnswering() to TemporaryFailure(Reason.NotAnswering),
            RefusedToken to SyncOutcome.TokenRefused,
            EntryDeletedElsewhere to SyncOutcome.Rejected(EntryDeletedElsewhere),
            RejectedEdit to SyncOutcome.Rejected(RejectedEdit),
        )
        for ((failure, outcome) in outcomes) {
            remote.enqueueViewer(Result.failure(failure))

            assertEquals(outcome, step.run(background))
            assertEquals(viewer(id = 7), database.viewerDao().viewer().first())
        }
    }

    @Test
    fun aViewerWhoLoggedInMeanwhileIsNotStored() = runStepTest { step, remote, database ->
        remote.enqueueViewer(Result.success(viewer(id = 8)))

        assertIs<SyncOutcome.Rejected>(step.run(background))

        assertNull(database.viewerDao().id())
    }

    @Test
    fun anAnswerFromBeforeAChangeDoesNotUndoIt() = runTest {
        val remote = ScriptedViewerRemoteDataSource(testClock())
        withDatabase { database ->
            database.viewerWriteDao().replace(viewer(id = 7))
            val savedOptions = SavedOptions()
            val options = ViewerOptionsImpl(remote, database, savedOptions)
            val changed = viewer(id = 7).copy(scoreFormat = ScoreFormat.POINT_3)
            remote.enqueueUpdate(Result.success(7))
            remote.enqueueViewer(Result.success(viewer(id = 7)))
            remote.enqueueViewer(Result.success(changed))
            remote.duringNextViewer { options.update(ViewerOption.Scores(ScoreFormat.POINT_3)).getOrThrow() }

            assertEquals(SyncOutcome.Done, ViewerSyncStep(remote, database, savedOptions).run(background))

            assertEquals(changed, database.viewerDao().viewer().first())
            assertEquals(2, remote.calls.count { it is Call.Viewer })
        }
    }

    private fun runStepTest(
        test: suspend (ViewerSyncStep, ScriptedViewerRemoteDataSource, AppDatabase) -> Unit,
    ): TestResult = runTest {
        val remote = ScriptedViewerRemoteDataSource(testClock())
        withDatabase { database -> test(ViewerSyncStep(remote, database, SavedOptions()), remote, database) }
    }
}
