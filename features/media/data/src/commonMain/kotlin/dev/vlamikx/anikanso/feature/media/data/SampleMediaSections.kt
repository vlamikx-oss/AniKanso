// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.media.data

import dev.vlamikx.anikanso.core.database.NESTED_PAGE_SIZE
import dev.vlamikx.anikanso.core.model.CharacterRole
import dev.vlamikx.anikanso.core.model.MediaRelation
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.PersonCard
import dev.vlamikx.anikanso.core.model.VoiceActorLanguage
import dev.vlamikx.anikanso.core.sample.SampleData
import dev.vlamikx.anikanso.core.sample.SampleMedia

/**
 * What the page of [media] shows further down in the Offline sample. It comes from its id, as the rest does. The first
 * title has more than a page of everything but relations, which have no pages, and more of those than its page shows.
 */
internal fun SampleData.sectionsOf(media: SampleMedia, voiceActors: VoiceActorLanguage) = FetchedSections(
    characters = charactersOf(media, voiceActors).page(1),
    staff = staffOf(media).page(1),
    relations = relationsOf(media),
    recommendations = recommendationsOf(media).page(1),
    stats = statsOf(media),
)

internal fun SampleData.charactersOf(media: SampleMedia, voiceActors: VoiceActorLanguage): List<FetchedCharacter> =
    characters.startingAt(media.place).take(media.size(characters.size)).mapIndexed { index, person ->
        FetchedCharacter(person, roleAt(index), voiceActor(media, media.place + index, voiceActors))
    }

internal fun SampleData.staffOf(media: SampleMedia): List<FetchedStaff> {
    val people = staff.startingAt(media.place)
    // The first one has two roles.
    val few = (listOf(people.first()) + people).zip(StaffRoles, ::FetchedStaff)
    if (!media.hasEverything) return few
    return few +
        (people + people).mapIndexed { index, person -> FetchedStaff(person, "In-Between Animation (ep $index)") }
}

/** Other titles of its type, an adult one among them for the title with everything. */
internal fun SampleData.recommendationsOf(of: SampleMedia): List<FetchedRecommendation> =
    media.filter { it.card.type == of.card.type }.startingAt(of.place + 1).filter { it != of }.let { others ->
        others.take(of.size(others.size)).mapIndexed { index, other ->
            FetchedRecommendation(other.card, rating = (others.size - index) * VOTES)
        }
    }

/** As AniList gives a list inside a media: 25 at a time, whatever it is asked for. */
internal fun <T> List<T>.page(number: Int): FetchedPage<T> = FetchedPage(
    items = drop((number - 1) * NESTED_PAGE_SIZE).take(NESTED_PAGE_SIZE),
    hasNextPage = size > number * NESTED_PAGE_SIZE,
)

private val SampleMedia.place: Int get() = card.id % SampleData.FIRST_ID

private val SampleMedia.hasEverything: Boolean get() = place == 0

/** How many of [all] a title has. Every second one has more than its page shows. */
private fun SampleMedia.size(all: Int): Int = when {
    hasEverything -> all
    place % 2 == 0 -> MANY
    else -> FEW
}

private fun roleAt(index: Int): CharacterRole = when {
    index < 2 -> CharacterRole.MAIN
    index < FEW -> CharacterRole.SUPPORTING
    else -> CharacterRole.BACKGROUND
}

/** An anime is dubbed in English too, but for a few of its characters. Nobody speaks a manga's. */
private fun SampleData.voiceActor(media: SampleMedia, place: Int, language: VoiceActorLanguage): PersonCard? = when {
    media.card.type == MediaType.MANGA -> null

    language == VoiceActorLanguage.JAPANESE -> staff[place % staff.size]

    language == VoiceActorLanguage.ENGLISH -> staff[(place + staff.size / 2) % staff.size]
        .takeIf { place % UNDUBBED != 0 }

    else -> null
}

/** The titles around it, and one of the other type. The title with everything has many more. */
internal fun SampleData.relationsOf(of: SampleMedia): List<FetchedRelation> {
    val (sameType, otherType) = media.partition { it.card.type == of.card.type }
    val at = sameType.indexOf(of)
    val origin = if (of.card.type == MediaType.ANIME) MediaRelation.SOURCE else MediaRelation.ADAPTATION
    val related = listOf(origin to otherType[at % otherType.size]) +
        AroundIt.mapNotNull { (offset, relation) -> sameType.getOrNull(at + offset)?.let { relation to it } } +
        sameType.drop(at + AroundIt.size).take(if (of.hasEverything) MANY else 0).map { MediaRelation.OTHER to it }
    return related.map { (relation, media) -> FetchedRelation(media.card, relation, FetchedDate(media.card.startYear)) }
}

private fun <T> List<T>.startingAt(place: Int): List<T> = (place % size).let { drop(it) + take(it) }

private const val MANY = 20
private const val FEW = 6
private const val VOTES = 7

/** One in this many characters has no English voice. */
private const val UNDUBBED = 4

private val AroundIt = mapOf(
    -1 to MediaRelation.PREQUEL,
    1 to MediaRelation.SEQUEL,
    2 to MediaRelation.SIDE_STORY,
    3 to MediaRelation.SPIN_OFF,
)

private val StaffRoles = listOf(
    "Director",
    "Storyboard (eps 1, 4, 9)",
    "Original Creator",
    "Series Composition",
    "Character Design",
    "Music",
    "Theme Song Performance (OP)",
    "Key Animation (eps 3, 7)",
)
