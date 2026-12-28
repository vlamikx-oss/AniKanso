// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.credits.domain

import androidx.paging.PagingData
import dev.vlamikx.anikanso.core.model.VoiceActorLanguage
import kotlinx.coroutines.flow.Flow

/** The pages of characters. The data Layer implements it. */
interface CreditsRepository {

    /**
     * The page of the character [characterId], now and each time it changes on the device. A collection is a visit: it asks
     * AniList, in one request, for the page and the first of its titles with voice actors who speak [voiceActors], when any
     * of it is missing or a week old, and with [refresh] in any case. A character that AniList doesn't have fails with
     * `AppError.NotFound`.
     */
    fun character(characterId: Int, voiceActors: VoiceActorLanguage, refresh: Boolean = false): Flow<CharacterPage>

    /**
     * The titles the character [characterId] is in, the most popular first. The first of them come with [character], which
     * has to be collected too, and AniList is asked for more at the end. When [character] fetches again, the list starts
     * again.
     */
    fun characterMedia(characterId: Int, voiceActors: VoiceActorLanguage): Flow<PagingData<CharacterMedia>>
}
