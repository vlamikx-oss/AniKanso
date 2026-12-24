// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.discover.domain

import dev.vlamikx.anikanso.core.model.MediaCard
import dev.vlamikx.anikanso.core.model.PersonCard

/**
 * One result of a search. Its [position], from 0, tells it from every other one, and the id of what it is may not:
 * AniList can move a result to the next page between two requests, and then it is there twice.
 */
sealed interface SearchResult {
    val position: Int

    data class Media(override val position: Int, val media: MediaCard) : SearchResult

    /** A character, a staff member or a studio. */
    data class Person(override val position: Int, val person: PersonCard) : SearchResult
}
