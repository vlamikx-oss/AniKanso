// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.sample

import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.PersonCard

/** Something that the staff member [person] did on the title [media], in the words AniList would use. */
data class SampleCrewMember(val media: SampleMedia, val person: PersonCard, val role: String)

/** A studio of the title [media]: the [main one][isMain], or a producer. */
data class SampleStudioCredit(val media: SampleMedia, val studio: PersonCard, val isMain: Boolean)

/**
 * Who worked on [media]. It comes from the title's id, so it is the same on each visit. Someone may be there several
 * times, with a role each. The first title has more than a page of them.
 */
fun SampleData.crewOf(media: SampleMedia): List<SampleCrewMember> {
    val people = staff.startingAt(media.place)
    // The first one has two roles.
    val few = (listOf(people.first()) + people).zip(CrewRoles)
    val crowd = if (media.place == 0) people + people else emptyList()
    return (few + crowd.mapIndexed { index, person -> person to crowdRole(index) })
        .map { (person, role) -> SampleCrewMember(media, person, role) }
}

/** What the staff member [staffId] did, on the newest titles first. A title is there once for each role. */
fun SampleData.rolesOfStaff(staffId: Int): List<SampleCrewMember> =
    newestMedia.flatMap { media -> crewOf(media).filter { it.person.id == staffId } }

/** The studios of [media], if it is an anime: one that made it, and one that produced it. */
fun SampleData.studiosOf(media: SampleMedia): List<SampleStudioCredit> {
    if (media.card.type != MediaType.ANIME) return emptyList()
    return listOf(true, false).map { isMain ->
        val place = if (isMain) media.place else media.place + 1
        SampleStudioCredit(media, studios[place % studios.size], isMain)
    }
}

/** The titles that the studio [studioId] made, the newest first. */
fun SampleData.mainTitlesOf(studioId: Int): List<SampleMedia> =
    newestMedia.filter { media -> studiosOf(media).any { it.isMain && it.studio.id == studioId } }

/** Every title, by when it starts. Of a manga only the year is known. */
internal val SampleData.newestMedia: List<SampleMedia>
    get() = media.sortedWith(
        compareByDescending<SampleMedia> { it.card.startYear }.thenByDescending { it.season?.season },
    )

private fun crowdRole(index: Int) = "In-Between Animation (ep $index)"

private val CrewRoles = listOf(
    "Director",
    "Storyboard (eps 1, 4, 9)",
    "Original Creator",
    "Series Composition",
    "Character Design",
    "Music",
    "Theme Song Performance (OP)",
    "Key Animation (eps 3, 7)",
)
