// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.credits.data

import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.common.Lane
import dev.vlamikx.anikanso.core.model.PersonKind
import dev.vlamikx.anikanso.core.model.VoiceActorLanguage
import kotlinx.coroutines.CompletableDeferred
import kotlin.time.Clock
import kotlin.time.Instant

/**
 * Stands in for AniList under the repository: it answers each call with the next queued answer and records the call,
 * at the time of the test's [clock] (ADR-0078). A call with no answer left fails the test. The three kinds of people
 * share a queue for what they have in common.
 */
internal class ScriptedCreditsRemoteDataSource(private val clock: Clock) : CreditsRemoteDataSource {

    private val people = ArrayDeque<CompletableDeferred<Result<FetchedPerson>>>()
    private val media = ArrayDeque<Result<FetchedPage<FetchedMedia>>>()
    private val characters = ArrayDeque<Result<FetchedPage<FetchedCharacter>>>()
    private val recorded = mutableListOf<Call>()

    /** Every call so far, the oldest first. */
    val calls: List<Call> get() = recorded.toList()

    /** Queues [answer] for the next call for a person that has none yet. */
    fun enqueuePerson(answer: Result<FetchedPerson>) {
        enqueueLatePerson().complete(answer)
    }

    /** Queues an answer that arrives once the test completes it. */
    fun enqueueLatePerson(): CompletableDeferred<Result<FetchedPerson>> =
        CompletableDeferred<Result<FetchedPerson>>().also { people += it }

    /** Queues [answer] for the next call for a later page of titles that has none yet. */
    fun enqueueMedia(answer: Result<FetchedPage<FetchedMedia>>) {
        media += answer
    }

    /** Queues [answer] for the next call of [staffCharacters] that has none yet. */
    fun enqueueCharacters(answer: Result<FetchedPage<FetchedCharacter>>) {
        characters += answer
    }

    override suspend fun character(id: Int, voiceActors: VoiceActorLanguage, lane: Lane): Result<FetchedPerson> =
        person(Call.Person(PersonKind.CHARACTER, id, lane, clock.now(), voiceActors))

    override suspend fun staff(id: Int, lane: Lane): Result<FetchedPerson> =
        person(Call.Person(PersonKind.STAFF, id, lane, clock.now()))

    override suspend fun studio(id: Int, lane: Lane): Result<FetchedPerson> =
        person(Call.Person(PersonKind.STUDIO, id, lane, clock.now()))

    override suspend fun characterMedia(
        id: Int,
        voiceActors: VoiceActorLanguage,
        page: Int,
        lane: Lane,
    ): Result<FetchedPage<FetchedMedia>> = media.answerTo(Call.Media(PersonKind.CHARACTER, id, page, lane, voiceActors))

    override suspend fun staffMedia(id: Int, page: Int, lane: Lane): Result<FetchedPage<FetchedMedia>> =
        media.answerTo(Call.Media(PersonKind.STAFF, id, page, lane))

    override suspend fun studioMedia(id: Int, page: Int, lane: Lane): Result<FetchedPage<FetchedMedia>> =
        media.answerTo(Call.Media(PersonKind.STUDIO, id, page, lane))

    override suspend fun staffCharacters(id: Int, page: Int, lane: Lane): Result<FetchedPage<FetchedCharacter>> =
        characters.answerTo(Call.Characters(id, page, lane))

    private suspend fun person(call: Call): Result<FetchedPerson> = people.answerTo(call).await()

    private fun <T> ArrayDeque<T>.answerTo(call: Call): T {
        recorded += call
        return checkNotNull(removeFirstOrNull()) { "No answer is queued for $call." }
    }

    /** One call: which method, with what, and when by the test clock where that matters. */
    sealed interface Call {
        data class Person(
            val kind: PersonKind,
            val id: Int,
            val lane: Lane,
            val at: Instant,
            val voiceActors: VoiceActorLanguage? = null,
        ) : Call

        data class Media(
            val kind: PersonKind,
            val id: Int,
            val page: Int,
            val lane: Lane,
            val voiceActors: VoiceActorLanguage? = null,
        ) : Call

        data class Characters(val staffId: Int, val page: Int, val lane: Lane) : Call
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
