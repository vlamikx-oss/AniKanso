// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.credits.presentation

import androidx.paging.PagingData
import dev.vlamikx.anikanso.core.model.VoiceActorLanguage
import dev.vlamikx.anikanso.feature.credits.domain.CharacterMedia
import dev.vlamikx.anikanso.feature.credits.domain.CharacterPage
import dev.vlamikx.anikanso.feature.credits.domain.CreditsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.onStart

/** Gives what the test sends to [page] and has in [titles], and records what the ViewModel asked for. */
internal class FakeCreditsRepository : CreditsRepository {

    val page = MutableSharedFlow<CharacterPage>(replay = 1)

    /** One for each time the page was collected: with voice actors of which language, and whether that was a refresh. */
    val loads = mutableListOf<Pair<VoiceActorLanguage, Boolean>>()

    override fun character(
        characterId: Int,
        voiceActors: VoiceActorLanguage,
        refresh: Boolean,
    ): Flow<CharacterPage> = page.onStart { loads += voiceActors to refresh }

    var titles: Flow<PagingData<CharacterMedia>> = flowOf(PagingData.empty())

    /** One for each time the list was opened. */
    val listLoads = mutableListOf<VoiceActorLanguage>()

    override fun characterMedia(characterId: Int, voiceActors: VoiceActorLanguage): Flow<PagingData<CharacterMedia>> {
        listLoads += voiceActors
        return titles
    }
}
