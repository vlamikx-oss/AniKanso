// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.credits.data

import dev.vlamikx.anikanso.core.common.Lane
import dev.vlamikx.anikanso.core.model.CharacterRole
import dev.vlamikx.anikanso.core.model.MediaCard
import dev.vlamikx.anikanso.core.model.PersonCard
import dev.vlamikx.anikanso.core.model.VoiceActorLanguage

/**
 * What the credits Feature asks AniList for. [ApolloCreditsRemoteDataSource] asks it,
 * [SampleCreditsRemoteDataSource] answers in the Offline sample, and [BoundCreditsRemoteDataSource] picks one
 * of them.
 *
 * Every method takes the lane of its request, because only the caller knows whether someone waits for the answer.
 */
internal interface CreditsRemoteDataSource {

    /**
     * The page of the character [characterId], with the first page of the titles it is in and with voice actors who speak
     * [voiceActors]. A failure is an `AppError`.
     */
    suspend fun character(
        characterId: Int,
        voiceActors: VoiceActorLanguage,
        lane: Lane = Lane.Now,
    ): Result<FetchedCharacter>

    /** A page of those titles alone, counted from 1, sorted as in [character]. */
    suspend fun characterMedia(
        characterId: Int,
        voiceActors: VoiceActorLanguage,
        page: Int,
        lane: Lane = Lane.Now,
    ): Result<FetchedMediaPage>
}

/** The page of a character. The titles are the most popular first. */
internal data class FetchedCharacter(val card: PersonCard, val info: StoredCharacter, val media: FetchedMediaPage)

/** Titles of all kinds, adult ones too. */
internal data class FetchedMediaPage(val items: List<FetchedMedia>, val hasNextPage: Boolean)

/** A title, with the character's role in it and the first of those who speak them in the language asked for. */
internal data class FetchedMedia(val card: MediaCard, val role: CharacterRole?, val voiceActor: PersonCard?)
