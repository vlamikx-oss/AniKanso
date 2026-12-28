// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.sample

import dev.vlamikx.anikanso.core.model.CharacterRole
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.PersonCard
import dev.vlamikx.anikanso.core.model.VoiceActorLanguage

/** A character of the title [media], with their role in it and who speaks them, if anyone does. */
data class SampleCastMember(
    val media: SampleMedia,
    val character: PersonCard,
    val role: CharacterRole,
    val voiceActor: PersonCard?,
)

/**
 * Who is in [media], with voice actors who speak [voiceActors]. It comes from the title's id, so it is the same on each
 * visit. The first title has every character, and the first character is in every title: both lists have several pages.
 */
fun SampleData.castOf(media: SampleMedia, voiceActors: VoiceActorLanguage): List<SampleCastMember> {
    val regular = characters.first()
    val own = characters.startingAt(media.place).take(media.castSize(characters.size))
    return (if (regular in own) own else own + regular).mapIndexed { index, character ->
        SampleCastMember(media, character, roleAt(index), voiceActor(media, media.place + index, voiceActors))
    }
}

/** The titles the character [characterId] is in, the most popular first. */
fun SampleData.rolesOf(characterId: Int, voiceActors: VoiceActorLanguage): List<SampleCastMember> =
    media.sortedByDescending { it.popularity }.mapNotNull { media ->
        castOf(media, voiceActors).find { it.character.id == characterId }
    }

/**
 * The parts that the staff member [staffId] plays in either language, the newest first. A character is there once for
 * each title.
 */
fun SampleData.partsOf(staffId: Int): List<SampleCastMember> = newestMedia.flatMap { media ->
    listOf(VoiceActorLanguage.JAPANESE, VoiceActorLanguage.ENGLISH).flatMap { castOf(media, it) }
        .filter { it.voiceActor?.id == staffId }
}

/** Where it is among the anime, or the manga. What the sample invents about it comes from this. */
val SampleMedia.place: Int get() = card.id % SampleData.FIRST_ID

/** How many of [all] a title has. Every second one has more than its page shows. */
private fun SampleMedia.castSize(all: Int): Int = when {
    place == 0 -> all
    place % 2 == 0 -> LARGE_CAST
    else -> SMALL_CAST
}

private fun roleAt(index: Int): CharacterRole = when {
    index < 2 -> CharacterRole.MAIN
    index < SMALL_CAST -> CharacterRole.SUPPORTING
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

/** All of them, from [place] on and round to the start again. */
fun <T> List<T>.startingAt(place: Int): List<T> = (place % size).let { drop(it) + take(it) }

private const val LARGE_CAST = 20
private const val SMALL_CAST = 6

/** One in this many characters has no English voice. */
private const val UNDUBBED = 4
