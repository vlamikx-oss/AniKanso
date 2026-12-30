// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.ui.media

import androidx.compose.runtime.Immutable
import dev.vlamikx.anikanso.core.model.AiringEpisode
import dev.vlamikx.anikanso.core.model.MediaCard
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.ScoreFormat
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.core.model.isAiringAnime
import dev.vlamikx.anikanso.core.model.isInProgress
import dev.vlamikx.anikanso.core.model.progressLimit
import dev.vlamikx.anikanso.core.model.progressTotal

/**
 * A Library entry as a [StandardItem], a [CompactItem], a [BlockItem] or an [EntryItem] shows it, in the Viewer's title
 * language and Score format.
 */
@Immutable
data class LibraryItem(
    val media: MediaCard,
    val status: MediaListStatus,
    val progress: Int,
    /** The raw score, from 0 to 100, where 0 is unscored. */
    val scoreRaw: Int,
    val scoreFormat: ScoreFormat,
    val titleLanguage: TitleLanguage?,
    /** How many episodes of an airing anime have aired so far. Null when that's unknown. */
    val airedEpisodes: Int? = null,
    /** The next episode to air, which the countdown counts to. */
    val nextEpisode: AiringEpisode? = media.nextAiringEpisode,
    /** Whether the row says what status it has, where its list doesn't: in a Custom list, in search or after an edit. */
    val showStatus: Boolean = false,
) {
    /** Whether it's being watched or read, for the first time or again. In a list, only such an entry counts on with +1. */
    internal val isInProgress: Boolean
        get() = status.isInProgress

    /** Whether nothing more is out than what's watched or read. */
    internal val isAtLimit: Boolean
        get() = media.progressLimit(airedEpisodes)?.let { progress >= it } == true

    internal val isCaughtUp: Boolean
        get() = isInProgress && isAtLimit

    internal val canAdvance: Boolean
        get() = isInProgress && !isAtLimit

    /** The aired episodes still to watch. Only an anime that airs, and is being watched, has new ones. */
    internal val newEpisodes: Int
        get() {
            if (!isInProgress || !media.isAiringAnime || airedEpisodes == null) return 0
            return maxOf(0, (media.progressLimit(airedEpisodes) ?: 0) - progress)
        }

    /** How much of the total is done, or of what has aired while no total is known. Null when neither is known. */
    internal val fractionDone: Float?
        get() = (media.progressTotal ?: airedEpisodes)?.takeIf {
            it > 0
        }?.let { (progress.toFloat() / it).coerceIn(0f, 1f) }
}
