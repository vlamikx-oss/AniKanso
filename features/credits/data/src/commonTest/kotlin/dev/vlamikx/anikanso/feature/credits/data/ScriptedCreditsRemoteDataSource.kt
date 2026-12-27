// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.credits.data

import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.common.Lane
import dev.vlamikx.anikanso.core.model.VoiceActorLanguage
import dev.vlamikx.anikanso.feature.credits.data.ScriptedCreditsRemoteDataSource.Call
import kotlinx.coroutines.CompletableDeferred
import kotlin.time.Clock
import kotlin.time.Instant

/**
 * Stands in for AniList under the repository: it answers each call with the next queued answer and records the call,
 * at the time of the test's [clock] (ADR-0078). A call with no answer left fails the test. Give each method you add its
 * own queue and its own [Call].
 */
internal class ScriptedCreditsRemoteDataSource(private val clock: Clock) : CreditsRemoteDataSource {

    private val characterAnswers = ArrayDeque<CompletableDeferred<Result<FetchedCharacter>>>()
    private val mediaAnswers = ArrayDeque<Result<FetchedMediaPage>>()
    private val recorded = mutableListOf<Call>()

    /** Every call so far, the oldest first. */
    val calls: List<Call> get() = recorded.toList()

    /** Queues [answer] for the next call of [character] that has none yet. */
    fun enqueueCharacter(answer: Result<FetchedCharacter>) {
        enqueueLateCharacter().complete(answer)
    }

    /** Queues an answer that arrives once the test completes it. */
    fun enqueueLateCharacter(): CompletableDeferred<Result<FetchedCharacter>> =
        CompletableDeferred<Result<FetchedCharacter>>().also { characterAnswers += it }

    /** Queues [answer] for the next call of [characterMedia] that has none yet. */
    fun enqueueMedia(answer: Result<FetchedMediaPage>) {
        mediaAnswers += answer
    }

    override suspend fun character(
        characterId: Int,
        voiceActors: VoiceActorLanguage,
        lane: Lane,
    ): Result<FetchedCharacter> {
        val call = Call.Character(characterId, voiceActors, lane, clock.now()).also { recorded += it }
        return checkNotNull(characterAnswers.removeFirstOrNull()) { "No answer is queued for $call." }.await()
    }

    override suspend fun characterMedia(
        characterId: Int,
        voiceActors: VoiceActorLanguage,
        page: Int,
        lane: Lane,
    ): Result<FetchedMediaPage> {
        val call = Call.Media(characterId, voiceActors, page, lane).also { recorded += it }
        return checkNotNull(mediaAnswers.removeFirstOrNull()) { "No answer is queued for $call." }
    }

    /** One call: which method, with what, and when by the test clock where that matters. */
    sealed interface Call {
        data class Character(val id: Int, val voiceActors: VoiceActorLanguage, val lane: Lane, val at: Instant) : Call

        data class Media(val id: Int, val voiceActors: VoiceActorLanguage, val page: Int, val lane: Lane) : Call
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
