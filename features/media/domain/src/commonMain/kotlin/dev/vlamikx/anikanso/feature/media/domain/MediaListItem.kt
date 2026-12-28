// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.media.domain

import dev.vlamikx.anikanso.core.model.MediaCard
import dev.vlamikx.anikanso.core.model.MediaRelation
import dev.vlamikx.anikanso.core.model.StaffNameLanguage
import dev.vlamikx.anikanso.core.model.TitleLanguage

/** The lists of a title that its page shows the start of, and that open whole. */
enum class MediaListKind { CHARACTERS, STAFF, RELATIONS, RECOMMENDATIONS }

/** One item of a whole list, at a [position] that counts from 0. The same person or title can be there twice. */
sealed interface MediaListItem {
    val position: Int

    data class Character(override val position: Int, val character: MediaCharacter) : MediaListItem

    data class Staff(override val position: Int, val staff: MediaStaff) : MediaListItem

    /** A relation or a Recommendation, which has no [relation]. */
    data class Title(override val position: Int, val media: MediaCard, val relation: MediaRelation?) : MediaListItem
}

/**
 * What a whole list needs besides its items: the [media] it is of, null while the device doesn't have it or while it [is
 * hidden][isHidden], because it is adult and adult content is off, and the languages that titles and people are named in.
 */
data class MediaListContext(
    val media: MediaCard?,
    val titleLanguage: TitleLanguage,
    val nameLanguage: StaffNameLanguage,
    val isHidden: Boolean = false,
)
