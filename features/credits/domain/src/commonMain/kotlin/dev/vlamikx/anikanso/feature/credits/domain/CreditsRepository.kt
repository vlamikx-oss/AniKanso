// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.credits.domain

import androidx.paging.PagingData
import dev.vlamikx.anikanso.core.model.PersonKind
import dev.vlamikx.anikanso.core.model.VoiceActorLanguage
import kotlinx.coroutines.flow.Flow

/** The pages of characters, staff and studios. The data Layer implements it. */
interface CreditsRepository {

    /**
     * The page of the person [id], now and each time it changes on the device. A collection is a visit: it asks AniList, in
     * one request, for the Info and the start of each list, when any of it is missing or a week old, and with [refresh] in
     * any case. A person that AniList doesn't have fails with `AppError.NotFound`.
     *
     * The titles of a character come with voice actors who speak [voiceActors], which changes nothing for the others.
     */
    fun person(kind: PersonKind, id: Int, voiceActors: VoiceActorLanguage, refresh: Boolean = false): Flow<PersonPage>

    /**
     * The titles of the person [id]: a character's by popularity, and the newest first for the others, of a studio only
     * those it was the main one of. Each title is there once.
     *
     * The first of them come with [person], which has to be collected too, and AniList is asked for more at the end. When
     * [person] fetches again, the list starts again.
     */
    fun media(kind: PersonKind, id: Int, voiceActors: VoiceActorLanguage): Flow<PagingData<PersonMedia>>

    /** The characters that the staff member [staffId] plays, each once, the last played first. It loads as [media]. */
    fun characters(staffId: Int): Flow<PagingData<PlayedCharacter>>
}
