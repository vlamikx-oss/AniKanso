// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.media.data

import dev.vlamikx.anikanso.core.model.CharacterRole
import dev.vlamikx.anikanso.core.model.MediaRelation
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.PersonCard
import dev.vlamikx.anikanso.core.model.VoiceActorLanguage
import dev.vlamikx.anikanso.core.sample.SampleData
import dev.vlamikx.anikanso.core.sample.SampleMedia

/** What the page of [media] shows further down in the Offline sample. It comes from its id, as the rest does. */
internal fun SampleData.sectionsOf(media: SampleMedia, voiceActors: VoiceActorLanguage): FetchedSections {
    val place = media.card.id % SampleData.FIRST_ID
    return FetchedSections(
        // Every second title has more than the page shows.
        characters = characters.startingAt(place).take(if (place % 2 == 0) MANY else FEW).mapIndexed { index, person ->
            FetchedCharacter(person, roleAt(index), voiceActor(media, place + index, voiceActors))
        }.asOnlyPage(),
        staff = staff.startingAt(place).take(StaffRoles.size - 1).let { people ->
            // The first one has two roles.
            (listOf(people.first()) + people).zip(StaffRoles, ::FetchedStaff)
        }.asOnlyPage(),
        relations = relationsOf(media),
    )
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

/** The titles around it, and one of the other type. */
private fun SampleData.relationsOf(of: SampleMedia): List<FetchedRelation> {
    val (sameType, otherType) = media.partition { it.card.type == of.card.type }
    val at = sameType.indexOf(of)
    val origin = if (of.card.type == MediaType.ANIME) MediaRelation.SOURCE else MediaRelation.ADAPTATION
    val related = listOf(origin to otherType[at % otherType.size]) +
        AroundIt.mapNotNull { (offset, relation) -> sameType.getOrNull(at + offset)?.let { relation to it } }
    return related.map { (relation, media) -> FetchedRelation(media.card, relation, FetchedDate(media.card.startYear)) }
}

private fun <T> List<T>.startingAt(place: Int): List<T> = (place % size).let { drop(it) + take(it) }

private fun <T> List<T>.asOnlyPage() = FetchedPage(this, hasNextPage = false)

private const val MANY = 20
private const val FEW = 6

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
