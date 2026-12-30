// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.media.data

import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.common.Lane
import dev.vlamikx.anikanso.core.model.VoiceActorLanguage
import kotlinx.coroutines.CompletableDeferred
import kotlin.time.Clock
import kotlin.time.Instant

/**
 * Stands in for AniList under the repository: it answers each call with the next queued answer and records the call,
 * at the time of the test's [clock] (ADR-0078). A call with no answer left fails the test. Give each method you add its
 * own queue and its own [Call].
 */
internal class ScriptedMediaRemoteDataSource(private val clock: Clock) : MediaRemoteDataSource {

    private val topAnswers = ArrayDeque<CompletableDeferred<Result<FetchedTop>>>()
    private val sectionsAnswers = ArrayDeque<CompletableDeferred<Result<FetchedSections>>>()
    private val pageAnswers = ArrayDeque<CompletableDeferred<Result<Any>>>()
    private val themeSongsAnswers = ArrayDeque<CompletableDeferred<Result<StoredThemeSongs>>>()
    private val recorded = mutableListOf<Call>()

    /** Every call so far, the oldest first. */
    val calls: List<Call> get() = recorded.toList()

    /** Queues [answer] for the next call of [top] that has none yet. */
    fun enqueueTop(answer: Result<FetchedTop>) {
        enqueueLateTop().complete(answer)
    }

    /** Queues an answer that arrives once the test completes it. */
    fun enqueueLateTop(): CompletableDeferred<Result<FetchedTop>> =
        CompletableDeferred<Result<FetchedTop>>().also { topAnswers += it }

    /** Queues [answer] for the next call of [sections] that has none yet. */
    fun enqueueSections(answer: Result<FetchedSections>) {
        enqueueLateSections().complete(answer)
    }

    fun enqueueLateSections(): CompletableDeferred<Result<FetchedSections>> =
        CompletableDeferred<Result<FetchedSections>>().also { sectionsAnswers += it }

    /** Queues [answer], a page of a list, for the next call that asks for one list alone. */
    fun enqueueList(answer: Result<Any>) {
        enqueueLateList().complete(answer)
    }

    fun enqueueLateList(): CompletableDeferred<Result<Any>> =
        CompletableDeferred<Result<Any>>().also { pageAnswers += it }

    /** Queues [answer] for the next call of [themeSongs] that has none yet. */
    fun enqueueThemeSongs(answer: Result<StoredThemeSongs>) {
        enqueueLateThemeSongs().complete(answer)
    }

    fun enqueueLateThemeSongs(): CompletableDeferred<Result<StoredThemeSongs>> =
        CompletableDeferred<Result<StoredThemeSongs>>().also { themeSongsAnswers += it }

    override suspend fun top(mediaId: Int, lane: Lane): Result<FetchedTop> {
        recorded += Call.Top(mediaId, lane, clock.now())
        return checkNotNull(topAnswers.removeFirstOrNull()) { "No answer is queued for call ${recorded.size}." }.await()
    }

    override suspend fun sections(mediaId: Int, voiceActors: VoiceActorLanguage, lane: Lane): Result<FetchedSections> {
        recorded += Call.Sections(mediaId, voiceActors, lane, clock.now())
        return checkNotNull(sectionsAnswers.removeFirstOrNull()) { "No answer is queued for call ${recorded.size}." }
            .await()
    }

    override suspend fun characters(
        mediaId: Int,
        voiceActors: VoiceActorLanguage,
        page: Int,
        lane: Lane,
    ): Result<FetchedPage<FetchedCharacter>> = answerList(Call.Characters(mediaId, voiceActors, page, lane))

    override suspend fun staff(mediaId: Int, page: Int, lane: Lane): Result<FetchedPage<FetchedStaff>> =
        answerList(Call.Staff(mediaId, page, lane))

    override suspend fun relations(mediaId: Int, lane: Lane): Result<FetchedPage<FetchedRelation>> =
        answerList(Call.Relations(mediaId, lane))

    override suspend fun recommendations(
        mediaId: Int,
        page: Int,
        lane: Lane,
    ): Result<FetchedPage<FetchedRecommendation>> = answerList(Call.Recommendations(mediaId, page, lane))

    override suspend fun themeSongs(mediaId: Int): Result<StoredThemeSongs> {
        recorded += Call.ThemeSongs(mediaId, clock.now())
        return checkNotNull(themeSongsAnswers.removeFirstOrNull()) { "No answer is queued for call ${recorded.size}." }
            .await()
    }

    private suspend inline fun <reified T : Any> answerList(call: Call): Result<T> {
        recorded += call
        return checkNotNull(pageAnswers.removeFirstOrNull()) {
            "No answer is queued for $call."
        }.await().map { it as T }
    }

    /** One call: which method, with what, and when by the test clock. */
    sealed interface Call {
        data class Top(val mediaId: Int, val lane: Lane, val at: Instant) : Call

        data class Sections(val mediaId: Int, val voiceActors: VoiceActorLanguage, val lane: Lane, val at: Instant) :
            Call

        data class Characters(val mediaId: Int, val voiceActors: VoiceActorLanguage, val page: Int, val lane: Lane) :
            Call

        data class Staff(val mediaId: Int, val page: Int, val lane: Lane) : Call

        data class Relations(val mediaId: Int, val lane: Lane) : Call

        data class Recommendations(val mediaId: Int, val page: Int, val lane: Lane) : Call

        data class ThemeSongs(val mediaId: Int, val at: Instant) : Call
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
