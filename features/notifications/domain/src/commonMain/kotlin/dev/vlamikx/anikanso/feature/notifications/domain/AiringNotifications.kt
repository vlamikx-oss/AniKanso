// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.notifications.domain

import dev.vlamikx.anikanso.core.model.LibraryEpisode
import dev.vlamikx.anikanso.core.model.TitleLanguage
import kotlinx.coroutines.flow.Flow

// What an Airing notification needs from outside this Feature. The Composition root binds the first two to the `api` of
// the Feature that has it, because no `domain` sees another Feature (ADR-0058).

/** When the episodes of the Library's anime air. */
fun interface LibraryEpisodes {

    /** Those that aired since yesterday or will soon, in the order they air. An adult title is there only if it may show. */
    suspend fun stored(): List<LibraryEpisode>
}

/** Whether the user wants Airing notifications. */
fun interface AiringSwitch {

    /** Now, and again each time the user changes it. */
    fun isOn(): Flow<Boolean>
}

/** Shows Airing notifications, in words. */
interface AiringNotifier {

    /** Says that the [episode] aired. [isFinal] when it is known to be the last. */
    suspend fun postEpisode(episode: LibraryEpisode, isFinal: Boolean, language: TitleLanguage?)

    /** Says once that all the [episodes] aired. */
    suspend fun postCombined(episodes: List<LibraryEpisode>, language: TitleLanguage?)
}
