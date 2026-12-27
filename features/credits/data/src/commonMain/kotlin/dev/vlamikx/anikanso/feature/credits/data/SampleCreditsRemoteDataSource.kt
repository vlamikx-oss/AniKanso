// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.credits.data

import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.common.Lane
import dev.vlamikx.anikanso.core.database.NESTED_PAGE_SIZE
import dev.vlamikx.anikanso.core.model.PersonCard
import dev.vlamikx.anikanso.core.model.VoiceActorLanguage
import dev.vlamikx.anikanso.core.model.nameIn
import dev.vlamikx.anikanso.core.sample.SampleData
import dev.vlamikx.anikanso.core.sample.rolesOf
import dev.zacsweers.metro.Inject

/**
 * Answers from the invented catalogue of the Offline sample, at once and always (ADR-0070). No test uses it. What the
 * catalogue doesn't say about a character comes from their id, so it is the same on each visit.
 */
@Inject
internal class SampleCreditsRemoteDataSource(private val sample: SampleData) : CreditsRemoteDataSource {

    override suspend fun character(
        characterId: Int,
        voiceActors: VoiceActorLanguage,
        lane: Lane,
    ): Result<FetchedCharacter> =
        of(characterId) { FetchedCharacter(it, it.info(), mediaPage(characterId, voiceActors, page = 1)) }

    override suspend fun characterMedia(
        characterId: Int,
        voiceActors: VoiceActorLanguage,
        page: Int,
        lane: Lane,
    ): Result<FetchedMediaPage> = of(characterId) { mediaPage(characterId, voiceActors, page) }

    private inline fun <T> of(characterId: Int, read: (PersonCard) -> T): Result<T> {
        val character = sample.characters.find { it.id == characterId } ?: return Result.failure(AppError.NotFound())
        return Result.success(read(character))
    }

    /** As AniList gives a list inside a character: 25 at a time. */
    private fun mediaPage(characterId: Int, voiceActors: VoiceActorLanguage, page: Int): FetchedMediaPage {
        val roles = sample.rolesOf(characterId, voiceActors)
        return FetchedMediaPage(
            items = roles.drop((page - 1) * NESTED_PAGE_SIZE).take(NESTED_PAGE_SIZE)
                .map { FetchedMedia(it.media.card, it.role, it.voiceActor) },
            hasNextPage = roles.size > page * NESTED_PAGE_SIZE,
        )
    }

    /** Every second one has everything, and the others what AniList knows of most. */
    private fun PersonCard.info(): StoredCharacter {
        val place = id % SampleData.FIRST_ID
        val isKnown = place % 2 == 0
        return StoredCharacter(
            alternativeNames = if (isKnown) listOf("Keeper of the Lamp", "Number $place") else emptyList(),
            spoilerNames = if (isKnown) listOf("The Moon") else emptyList(),
            favourites = MOST_FAVOURITES / (place + 1),
            // Of most characters, AniList knows no year.
            birthMonth = place % MONTHS + 1,
            birthDay = place % LATEST_DAY + 1,
            age = if (isKnown) "${YOUNGEST + place % AGES}" else null,
            gender = listOf("Female", "Male", "Non-binary")[place % GENDERS],
            bloodType = listOf("A", "B", "O", "AB")[place % BLOOD_TYPES].takeIf { isKnown },
            description = description(isKnown),
        )
    }

    private fun PersonCard.description(isLong: Boolean): String {
        val start =
            "<p><strong>Occupation:</strong> Invented<br />\n<strong>Hobbies:</strong> Letters, long walks</p>" +
                "\n<p>${nameIn(
                    language = null,
                )} has never been seen, and <em>everybody</em> has an opinion on them.</p>"
        if (!isLong) return start
        return "$start\n<p>Some say that they lit the lamp at the end of the pier. In the last chapter, " +
            "<span class='markdown_spoiler'><span>they turn out to be the moon</span></span>, as " +
            "<a href='https://example.com/moon'>the keeper</a> knew all along.</p>"
    }
}

private const val MOST_FAVOURITES = 23_400
private const val MONTHS = 12
private const val LATEST_DAY = 28
private const val YOUNGEST = 14
private const val AGES = 30
private const val GENDERS = 3
private const val BLOOD_TYPES = 4
