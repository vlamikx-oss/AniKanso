// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.credits.data

import dev.vlamikx.anikanso.core.common.Lane
import dev.vlamikx.anikanso.core.model.CharacterRole
import dev.vlamikx.anikanso.core.model.MediaCard
import dev.vlamikx.anikanso.core.model.MediaTitle
import dev.vlamikx.anikanso.core.model.PersonCard
import dev.vlamikx.anikanso.core.model.VoiceActorLanguage

/**
 * What the credits Feature asks AniList for. [ApolloCreditsRemoteDataSource] asks it,
 * [SampleCreditsRemoteDataSource] answers in the Offline sample, and [BoundCreditsRemoteDataSource] picks one
 * of them.
 *
 * Every method takes the lane of its request, because only the caller knows whether someone waits for the answer. A
 * failure is an `AppError`. The first page of each list comes with its person, and pages count from 1.
 */
internal interface CreditsRemoteDataSource {

    /** The character [id]. The titles come with voice actors who speak [voiceActors], the most popular first. */
    suspend fun character(id: Int, voiceActors: VoiceActorLanguage, lane: Lane = Lane.Now): Result<FetchedPerson>

    suspend fun characterMedia(
        id: Int,
        voiceActors: VoiceActorLanguage,
        page: Int,
        lane: Lane = Lane.Now,
    ): Result<FetchedPage<FetchedMedia>>

    /** The staff member [id], with the titles they worked on and the characters they play, both the newest first. */
    suspend fun staff(id: Int, lane: Lane = Lane.Now): Result<FetchedPerson>

    suspend fun staffMedia(id: Int, page: Int, lane: Lane = Lane.Now): Result<FetchedPage<FetchedMedia>>

    suspend fun staffCharacters(id: Int, page: Int, lane: Lane = Lane.Now): Result<FetchedPage<FetchedCharacter>>

    /** The studio [id], with the titles it was the main studio of, the newest first. */
    suspend fun studio(id: Int, lane: Lane = Lane.Now): Result<FetchedPerson>

    suspend fun studioMedia(id: Int, page: Int, lane: Lane = Lane.Now): Result<FetchedPage<FetchedMedia>>
}

/** What the page of a character, a staff member or a studio needs at once. Only staff play [characters]. */
internal data class FetchedPerson(
    val card: PersonCard,
    val info: StoredPerson,
    val media: FetchedPage<FetchedMedia>,
    val characters: FetchedPage<FetchedCharacter> = FetchedPage(emptyList(), hasNextPage = false),
)

/** Items of all kinds, adult ones too. */
internal data class FetchedPage<out T>(val items: List<T>, val hasNextPage: Boolean)

/**
 * A title. One of a character has their [role] in it and the first of those who speak them in the language asked for. One
 * of a staff member has a thing that they did there, and is listed again for each other one.
 */
internal data class FetchedMedia(
    val card: MediaCard,
    val role: CharacterRole? = null,
    val voiceActor: PersonCard? = null,
    val staffRole: String? = null,
)

/** A character in one of the titles where a staff member plays them. They are listed again for each other one. */
internal data class FetchedCharacter(val card: PersonCard, val title: MediaTitle?, val isAdult: Boolean)
