// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.profile.data

import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.common.Lane
import dev.vlamikx.anikanso.core.model.FavouriteKind
import kotlinx.coroutines.CompletableDeferred
import kotlin.time.Clock
import kotlin.time.Instant

/**
 * Stands in for AniList under the repository: it answers each call with the next queued answer and records the call,
 * at the time of the test's [clock] (ADR-0078). A call with no answer left fails the test. Give each method you add its
 * own queue and its own [Call].
 */
internal class ScriptedProfileRemoteDataSource(private val clock: Clock) : ProfileRemoteDataSource {

    private val statsAnswers = ArrayDeque<CompletableDeferred<Result<ViewerStats>>>()
    private val favouritesAnswers = ArrayDeque<CompletableDeferred<Result<ViewerFavourites>>>()
    private val toggleAnswers = ArrayDeque<CompletableDeferred<Result<FetchedFavourites>>>()
    private val reorderAnswers = ArrayDeque<CompletableDeferred<Result<Unit>>>()
    private val recorded = mutableListOf<Call>()

    /** Every call so far, the oldest first. */
    val calls: List<Call> get() = recorded.toList()

    /** Queues [answer] for the next call of [stats] that has none yet. */
    fun enqueueStats(answer: Result<ViewerStats>) {
        enqueueLateStats().complete(answer)
    }

    /** Queues an answer that arrives once the test completes it. */
    fun enqueueLateStats(): CompletableDeferred<Result<ViewerStats>> =
        CompletableDeferred<Result<ViewerStats>>().also { statsAnswers += it }

    override suspend fun stats(lane: Lane): Result<ViewerStats> {
        recorded += Call.Stats(lane, clock.now())
        return checkNotNull(statsAnswers.removeFirstOrNull()) { "No answer is queued for call ${recorded.size}." }
            .await()
    }

    /** Queues [answer] for the next call of [favourites] that has none yet. */
    fun enqueueFavourites(answer: Result<ViewerFavourites>) {
        enqueueLateFavourites().complete(answer)
    }

    /** Queues an answer that arrives once the test completes it. */
    fun enqueueLateFavourites(): CompletableDeferred<Result<ViewerFavourites>> =
        CompletableDeferred<Result<ViewerFavourites>>().also { favouritesAnswers += it }

    override suspend fun favourites(kinds: Set<FavouriteKind>, page: Int, lane: Lane): Result<ViewerFavourites> {
        recorded += Call.Favourites(kinds, page, lane)
        return checkNotNull(favouritesAnswers.removeFirstOrNull()) { "No answer is queued for call ${recorded.size}." }
            .await()
    }

    /** Queues [answer] for the next call of [toggleFavourite] that has none yet. */
    fun enqueueToggle(answer: Result<FetchedFavourites>) {
        enqueueLateToggle().complete(answer)
    }

    /** Queues an answer that arrives once the test completes it. */
    fun enqueueLateToggle(): CompletableDeferred<Result<FetchedFavourites>> =
        CompletableDeferred<Result<FetchedFavourites>>().also { toggleAnswers += it }

    override suspend fun toggleFavourite(kind: FavouriteKind, id: Int, lane: Lane): Result<FetchedFavourites> {
        recorded += Call.Toggle(kind, id, lane)
        return checkNotNull(toggleAnswers.removeFirstOrNull()) { "No answer is queued for call ${recorded.size}." }
            .await()
    }

    /** Queues [answer] for the next call of [reorderFavourites] that has none yet. */
    fun enqueueReorder(answer: Result<Unit>) {
        enqueueLateReorder().complete(answer)
    }

    /** Queues an answer that arrives once the test completes it. */
    fun enqueueLateReorder(): CompletableDeferred<Result<Unit>> =
        CompletableDeferred<Result<Unit>>().also { reorderAnswers += it }

    override suspend fun reorderFavourites(kind: FavouriteKind, ids: List<Int>, lane: Lane): Result<Unit> {
        recorded += Call.Reorder(kind, ids, lane)
        return checkNotNull(reorderAnswers.removeFirstOrNull()) { "No answer is queued for call ${recorded.size}." }
            .await()
    }

    /** One call: which method, with what, and when by the test clock. */
    sealed interface Call {
        data class Stats(val lane: Lane, val at: Instant) : Call
        data class Favourites(val kinds: Set<FavouriteKind>, val page: Int, val lane: Lane) : Call
        data class Toggle(val kind: FavouriteKind, val id: Int, val lane: Lane) : Call
        data class Reorder(val kind: FavouriteKind, val ids: List<Int>, val lane: Lane) : Call
    }

    companion object {
        /** AniList no longer accepts the Viewer's token. */
        val RefusedToken = AppError.TokenRefused()

        /** The Library entry to change was deleted elsewhere, so its id is gone. */
        val EntryDeletedElsewhere = AppError.Validation.InvalidId()

        /** AniList finds something wrong with an edit, and would again. */
        val RejectedEdit = AppError.Validation.Other(listOf("The score must be a number."))
    }
}
