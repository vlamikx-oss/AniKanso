// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.profile.data

import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.common.DispatcherProvider
import dev.vlamikx.anikanso.core.common.ViewerWork
import dev.vlamikx.anikanso.core.common.cancelChildrenAndJoin
import dev.vlamikx.anikanso.core.common.mapFailure
import dev.vlamikx.anikanso.core.common.runSuspendCatching
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.ExposeImplBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import dev.zacsweers.metro.binding
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Runs what the Viewer changes about their Favourites, until they log out. */
@SingleIn(AppScope::class)
@ContributesIntoSet(AppScope::class, binding = binding<ViewerWork>())
@ExposeImplBinding // For the classes here that make the changes.
@Inject
internal class FavouriteChanges(private val tapped: TappedHearts, dispatchers: DispatcherProvider) : ViewerWork {

    /** A change runs here, not in whoever asked for it: their page may close before AniList answers. */
    private val scope = CoroutineScope(SupervisorJob() + dispatchers.default)

    private val requests = Mutex()

    /** Finishes the [change] even when the caller is cancelled. A failure is an `AppError`. */
    suspend fun finish(change: suspend () -> Result<Unit>): Result<Unit> = scope.async {
        runSuspendCatching { change() }.mapFailure { AppError.Unknown(it) }.getOrElse { Result.failure(it) }
    }.await()

    /** Asks AniList one thing at a time, so that each answer is compared with what the one before it left. */
    suspend fun <T> oneAtATime(request: suspend () -> T): T = requests.withLock { request() }

    override suspend fun cancelRunning() {
        scope.cancelChildrenAndJoin()
        tapped.clear()
    }
}
