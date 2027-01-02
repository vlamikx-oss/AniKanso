// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.notifications.domain

import dev.vlamikx.anikanso.core.model.LibraryEpisode
import dev.vlamikx.anikanso.core.model.MediaCover
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.MediaTitle
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.core.testing.TestStart
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

/** Everything around the Airing notifications, in memory. */
internal class FakeAiringSurroundings(postedThrough: Instant?, vararg episodes: LibraryEpisode) :
    LibraryEpisodes,
    AiringSwitch,
    NotificationsRepository,
    AiringNotifier {
    val stored = MutableStateFlow(episodes.toList())
    val switch = MutableStateFlow(true)
    val mark = MutableStateFlow(postedThrough)

    /** What was posted, the oldest first. */
    val posted = mutableListOf<String>()

    /** How long the system takes to show one. */
    var postTakes = Duration.ZERO

    override fun stored() = stored

    override fun isOn() = switch

    override fun postedThrough() = mark

    override suspend fun setPostedThrough(time: Instant) {
        mark.value = time
    }

    override suspend fun titleLanguage(): TitleLanguage? = null

    override suspend fun postEpisode(episode: LibraryEpisode, isFinal: Boolean, language: TitleLanguage?) {
        delay(postTakes)
        posted += if (isFinal) "${episode.episode} final" else "${episode.episode}"
    }

    override suspend fun postCombined(episodes: List<LibraryEpisode>, language: TitleLanguage?) {
        posted += "combined ${episodes.joinToString { "${it.episode}" }}"
    }
}

/** An episode that aired some time [ago], or will when that is negative. */
internal fun aired(
    episode: Int = 5,
    ago: Duration = 1.hours,
    status: MediaListStatus = MediaListStatus.CURRENT,
    progress: Int = 4,
    episodes: Int? = null,
) = LibraryEpisode(
    mediaId = 1,
    episode = episode,
    airingAt = TestStart - ago,
    status = status,
    progress = progress,
    title = MediaTitle(romaji = "Title", english = null, native = null),
    episodes = episodes,
    cover = MediaCover(medium = null, large = null, extraLarge = null, color = null),
    isAdult = false,
)
