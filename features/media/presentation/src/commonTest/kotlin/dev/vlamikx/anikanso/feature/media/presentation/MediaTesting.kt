// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.media.presentation

import dev.vlamikx.anikanso.core.model.AiringEpisode
import dev.vlamikx.anikanso.core.model.MediaCard
import dev.vlamikx.anikanso.core.model.MediaCover
import dev.vlamikx.anikanso.core.model.MediaFormat
import dev.vlamikx.anikanso.core.model.MediaStatus
import dev.vlamikx.anikanso.core.model.MediaTitle
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.testing.TestStart
import dev.vlamikx.anikanso.feature.media.domain.MediaTop
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours

internal val testMedia = MediaCard(
    id = 7,
    type = MediaType.ANIME,
    format = MediaFormat.TV,
    status = MediaStatus.RELEASING,
    isAdult = false,
    title = MediaTitle(romaji = "Tomoshibi", english = "Lantern", native = "灯火"),
    cover = MediaCover(medium = null, large = null, extraLarge = null, color = "#1a78bb"),
    episodes = 12,
    chapters = null,
    volumes = null,
    startYear = 2026,
    weightedScore = 84,
    genres = emptyList(),
    nextAiringEpisode = AiringEpisode(episode = 7, airingAt = TestStart + 2.days + 4.hours),
)

internal val testTop =
    MediaTop(bannerImage = null, duration = 24, meanScore = 85, popularity = 125_312, favourites = 3_649)
