// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.sample

import dev.vlamikx.anikanso.core.model.PersonCard
import dev.vlamikx.anikanso.core.model.PersonKind
import dev.vlamikx.anikanso.core.model.PersonName
import dev.vlamikx.anikanso.core.model.ScoreFormat
import dev.vlamikx.anikanso.core.model.StaffNameLanguage
import dev.vlamikx.anikanso.core.model.TitleLanguage
import kotlinx.datetime.TimeZone
import kotlin.time.Instant

/**
 * Everything the Offline sample shows, invented: titles, people, a Viewer and their Library (ADR-0070). Every id is
 * [FIRST_ID] or above, far over AniList's, and nothing has an image URL, only a cover colour.
 *
 * Its times follow [startedAt], the moment the sample started, in the device's time zone: some episodes air earlier and
 * some later that day, the Season is the current one, and the Library's changes count back from it. A Feature's own
 * fixtures, such as the Inbox's notifications, count back from it as well.
 */
class SampleData(val startedAt: Instant, timeZone: TimeZone) {

    private val calendar = SampleCalendar(startedAt, timeZone)
    private val catalogue = SampleCatalogue(calendar)

    /** Every anime, then every manga. */
    val media: List<SampleMedia> = catalogue.anime + catalogue.manga

    /** Every genre and tag that a search can filter by: the titles have each of them. */
    val genres: List<String> = media.flatMap { it.card.genres }.distinct().sorted()
    val tags: List<SampleTag> = TagOfGenre.values + Protagonists + AdultTag

    /** The last and the next episodes of every airing anime, by the time they air. */
    val airingSchedule: List<SampleAiring> = catalogue.airingSchedule

    val characters: List<PersonCard> = people(PersonKind.CHARACTER, CharacterNames)
    val staff: List<PersonCard> = people(PersonKind.STAFF, StaffNames)
    val studios: List<PersonCard> = people(PersonKind.STUDIO, StudioNames)

    val viewer: SampleViewer = SampleViewer(
        id = FIRST_ID,
        name = "Kansou",
        titleLanguage = TitleLanguage.ENGLISH,
        staffNameLanguage = StaffNameLanguage.ROMAJI_WESTERN,
        scoreFormat = ScoreFormat.POINT_10_DECIMAL,
        displayAdultContent = true,
        animeCustomLists = SampleCustomLists,
    )

    /** The Viewer's Library, last change first. */
    val library: List<SampleLibraryEntry> = sampleLibrary(catalogue, calendar)

    companion object {
        /** The lowest id in the sample. */
        const val FIRST_ID = 1_000_000_000
    }
}

/** AniList's ids overlap between the kinds, and so do these. */
private fun people(kind: PersonKind, names: List<PersonName>) =
    names.mapIndexed { index, name -> PersonCard(kind, id = SampleData.FIRST_ID + index, name = name) }
