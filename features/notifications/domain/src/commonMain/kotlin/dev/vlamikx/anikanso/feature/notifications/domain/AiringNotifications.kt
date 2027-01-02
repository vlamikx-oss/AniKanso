// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.notifications.domain

import dev.vlamikx.anikanso.core.model.MediaCover
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.MediaTitle
import dev.vlamikx.anikanso.core.model.TitleLanguage
import kotlinx.coroutines.flow.Flow
import kotlin.time.Instant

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

/** One [episode] of an anime in the Library, and what its entry and its media say. */
data class LibraryEpisode(
    val mediaId: Int,
    val episode: Int,
    val airingAt: Instant,
    val status: MediaListStatus,
    /** How many episodes the Viewer has watched. */
    val progress: Int,
    val title: MediaTitle,
    /** How many episodes the anime has in all, or null while nobody knows. */
    val episodes: Int?,
    val cover: MediaCover,
    val isAdult: Boolean,
)
