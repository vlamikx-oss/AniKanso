// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.media.domain

import dev.vlamikx.anikanso.core.model.CharacterRole
import dev.vlamikx.anikanso.core.model.MediaCard
import dev.vlamikx.anikanso.core.model.MediaRelation
import dev.vlamikx.anikanso.core.model.PersonCard
import dev.vlamikx.anikanso.core.model.StaffNameLanguage
import dev.vlamikx.anikanso.core.model.TitleLanguage

/**
 * The start of each list that the page of a title shows further down and its [stats], its titles named in [titleLanguage] and its
 * people in [nameLanguage]. A list is null until it was fetched, as the stats are, and empty when AniList has nothing for it.
 */
data class MediaSections(
    val characters: SectionStart<MediaCharacter>?,
    val staff: SectionStart<MediaStaff>?,
    val relations: SectionStart<RelatedMedia>?,
    /** What AniList's users recommend to who liked the title, the most votes first. */
    val recommendations: SectionStart<MediaCard>?,
    val stats: MediaStats?,
    val titleLanguage: TitleLanguage,
    val nameLanguage: StaffNameLanguage,
) {
    companion object {
        /** How many items of each list there are at most. */
        const val SIZE = 15
    }
}

/** The first [items] of a list, and whether it [has more][hasMore] than those. */
data class SectionStart<out T>(val items: List<T>, val hasMore: Boolean = false)

/** A [character], how much of the title they are in, and who speaks them, if someone does in the language asked for. */
data class MediaCharacter(val character: PersonCard, val role: CharacterRole?, val voiceActor: PersonCard?)

/** Someone who worked on the title, and as what, in AniList's words. */
data class MediaStaff(val person: PersonCard, val role: String?)

/** Another title, and what it is to this one: a [relation] of `PREQUEL` is what comes before. */
data class RelatedMedia(val media: MediaCard, val relation: MediaRelation)
