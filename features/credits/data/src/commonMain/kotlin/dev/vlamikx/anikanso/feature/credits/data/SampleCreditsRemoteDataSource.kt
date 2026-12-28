// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.credits.data

import dev.vlamikx.anikanso.core.common.AppError
import dev.vlamikx.anikanso.core.common.Lane
import dev.vlamikx.anikanso.core.database.NESTED_PAGE_SIZE
import dev.vlamikx.anikanso.core.model.PersonCard
import dev.vlamikx.anikanso.core.model.VoiceActorLanguage
import dev.vlamikx.anikanso.core.sample.SampleData
import dev.vlamikx.anikanso.core.sample.mainTitlesOf
import dev.vlamikx.anikanso.core.sample.partsOf
import dev.vlamikx.anikanso.core.sample.rolesOf
import dev.vlamikx.anikanso.core.sample.rolesOfStaff
import dev.zacsweers.metro.Inject

/**
 * Answers from the invented catalogue of the Offline sample, at once and always (ADR-0070). No test uses it. What the
 * catalogue doesn't say about a person comes from their id, so it is the same on each visit.
 */
@Inject
internal class SampleCreditsRemoteDataSource(private val sample: SampleData) : CreditsRemoteDataSource {

    override suspend fun character(id: Int, voiceActors: VoiceActorLanguage, lane: Lane): Result<FetchedPerson> =
        sample.characters.find(id) { FetchedPerson(it, it.characterInfo(), titles(id, voiceActors).page(1)) }

    override suspend fun characterMedia(
        id: Int,
        voiceActors: VoiceActorLanguage,
        page: Int,
        lane: Lane,
    ): Result<FetchedPage<FetchedMedia>> = sample.characters.find(id) { titles(id, voiceActors).page(page) }

    override suspend fun staff(id: Int, lane: Lane): Result<FetchedPerson> = sample.staff.find(id) {
        FetchedPerson(it, it.staffInfo(year), work(id).page(1), characters(id).page(1))
    }

    override suspend fun staffMedia(id: Int, page: Int, lane: Lane): Result<FetchedPage<FetchedMedia>> =
        sample.staff.find(id) { work(id).page(page) }

    override suspend fun staffCharacters(id: Int, page: Int, lane: Lane): Result<FetchedPage<FetchedCharacter>> =
        sample.staff.find(id) { characters(id).page(page) }

    override suspend fun studio(id: Int, lane: Lane): Result<FetchedPerson> = sample.studios.find(id) {
        FetchedPerson(it, StoredPerson(favourites = it.favourites()), productions(id).page(1))
    }

    override suspend fun studioMedia(id: Int, page: Int, lane: Lane): Result<FetchedPage<FetchedMedia>> =
        sample.studios.find(id) { productions(id).page(page) }

    private inline fun <T> List<PersonCard>.find(id: Int, read: (PersonCard) -> T): Result<T> {
        val person = find { it.id == id } ?: return Result.failure(AppError.NotFound())
        return Result.success(read(person))
    }

    private fun titles(characterId: Int, voiceActors: VoiceActorLanguage) =
        sample.rolesOf(characterId, voiceActors).map { FetchedMedia(it.media.card, it.role, it.voiceActor) }

    private fun work(staffId: Int) =
        sample.rolesOfStaff(staffId).map { FetchedMedia(it.media.card, staffRole = it.role) }

    private fun characters(staffId: Int) = sample.partsOf(staffId).map { part ->
        part.media.card.let { FetchedCharacter(part.character, it.title, it.isAdult) }
    }

    private fun productions(studioId: Int) = sample.mainTitlesOf(studioId).map { FetchedMedia(it.card) }

    private val year: Int get() = sample.media.maxOf { it.card.startYear ?: 0 }

    /** As AniList gives a list inside a person: 25 at a time. */
    private fun <T> List<T>.page(number: Int) = FetchedPage(
        items = drop((number - 1) * NESTED_PAGE_SIZE).take(NESTED_PAGE_SIZE),
        hasNextPage = size > number * NESTED_PAGE_SIZE,
    )
}
