// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.credits.presentation

import androidx.paging.PagingData
import dev.vlamikx.anikanso.core.model.PersonKind
import dev.vlamikx.anikanso.core.model.VoiceActorLanguage
import dev.vlamikx.anikanso.feature.credits.domain.CreditsRepository
import dev.vlamikx.anikanso.feature.credits.domain.PersonMedia
import dev.vlamikx.anikanso.feature.credits.domain.PersonPage
import dev.vlamikx.anikanso.feature.credits.domain.PlayedCharacter
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.onStart

/** Gives what the test sends to [page] and has in [titles] and [played], and records what the ViewModel asked for. */
internal class FakeCreditsRepository : CreditsRepository {

    val page = MutableSharedFlow<PersonPage>(replay = 1)

    /** One for each time the page was collected: with voice actors of which language, and whether that was a refresh. */
    val loads = mutableListOf<Pair<VoiceActorLanguage, Boolean>>()

    override fun person(
        kind: PersonKind,
        id: Int,
        voiceActors: VoiceActorLanguage,
        refresh: Boolean,
    ): Flow<PersonPage> = page.onStart { loads += voiceActors to refresh }

    var titles: Flow<PagingData<PersonMedia>> = flowOf(PagingData.empty())

    /** One for each time the list was opened. */
    val listLoads = mutableListOf<VoiceActorLanguage>()

    override fun media(kind: PersonKind, id: Int, voiceActors: VoiceActorLanguage): Flow<PagingData<PersonMedia>> {
        listLoads += voiceActors
        return titles
    }

    var played: Flow<PagingData<PlayedCharacter>> = flowOf(PagingData.empty())

    /** The staff members whose characters were opened. */
    val characterLoads = mutableListOf<Int>()

    override fun characters(staffId: Int): Flow<PagingData<PlayedCharacter>> {
        characterLoads += staffId
        return played
    }
}
