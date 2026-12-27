// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.sample

import dev.vlamikx.anikanso.core.model.MediaFormat
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.MediaSeason
import dev.vlamikx.anikanso.core.model.MediaStatus
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.Season
import dev.vlamikx.anikanso.core.model.VoiceActorLanguage
import kotlinx.datetime.FixedOffsetTimeZone
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.UtcOffset
import kotlinx.datetime.toLocalDateTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant

/** What the Offline sample promises the screens (ADR-0070), whenever and wherever it starts. */
class SampleDataTest {

    private val sample = SampleData(Instant.parse("2026-11-18T18:00:00Z"), TimeZone.UTC)

    @Test
    fun everyIdIsFarAboveAniListsAndNamesOneThing() {
        val ids = listOf(
            sample.media.map { it.card.id },
            sample.characters.map { it.id },
            sample.staff.map { it.id },
            sample.studios.map { it.id },
            sample.library.map { it.id },
        )

        for (ofOneKind in ids) {
            assertTrue(ofOneKind.isNotEmpty())
            assertTrue(ofOneKind.all { it >= 1_000_000_000 })
            assertEquals(ofOneKind.distinct(), ofOneKind)
        }
        assertTrue(sample.viewer.id >= 1_000_000_000)
    }

    @Test
    fun aTitleCanHaveMoreThanTwoPagesOfCharacters() {
        assertTrue(sample.characters.size > 50)
        assertEquals(sample.characters.distinctBy { it.name }, sample.characters)
    }

    @Test
    fun aCharacterIsInEveryTitleThatListsThem() {
        val language = VoiceActorLanguage.JAPANESE
        for (character in sample.characters) {
            val titles = sample.rolesOf(character.id, language)
            assertTrue(titles.isNotEmpty())
            assertEquals(titles.sortedByDescending { it.media.popularity }, titles)
            assertTrue(titles.all { it in sample.castOf(it.media, language) })
        }
        // More than two of AniList's pages.
        assertTrue(sample.rolesOf(sample.characters.first().id, language).size > 50)
    }

    @Test
    fun someoneWorkedOnTheTitlesThatSaySoAndPlayedTheirCharacters() {
        val person = sample.staff.first()
        val work = sample.rolesOfStaff(person.id)
        assertEquals(work.sortedByDescending { it.media.card.startYear }, work)
        assertTrue(work.all { it in sample.crewOf(it.media) })
        // A title with two roles is on both sides of the end of AniList's first page, of someone at least.
        assertTrue(
            sample.staff.any { staff ->
                sample.rolesOfStaff(staff.id).let { it.size > PAGE && it[PAGE - 1].media == it[PAGE].media }
            },
        )

        val parts = sample.partsOf(person.id)
        val characters = parts.map { it.character }.distinct()
        assertTrue(parts.size > PAGE)
        assertTrue(characters.size > parts.take(PAGE).distinctBy { it.character }.size)
    }

    @Test
    fun aStudioMadeTheTitlesThatSaySo() {
        for (studio in sample.studios) {
            val titles = sample.mainTitlesOf(studio.id)
            assertTrue(titles.isNotEmpty())
            assertTrue(titles.all { media -> sample.studiosOf(media).first { it.isMain }.studio == studio })
        }
    }

    @Test
    fun coversAreColoursAndNothingHasAnImage() {
        for (cover in sample.media.map { it.card.cover }) {
            assertTrue(assertNotNull(cover.color).matches(Regex("#[0-9a-f]{6}")))
            assertEquals(listOf(null, null, null), listOf(cover.medium, cover.large, cover.extraLarge))
        }
        assertTrue((sample.characters + sample.staff + sample.studios).all { it.image == null })
    }

    @Test
    fun everyTitleIsItsOwn() {
        val titles = sample.media.map { it.card.title.romaji }

        assertEquals(titles.distinct(), titles)
        assertTrue(sample.media.all { it.card.genres.isNotEmpty() && it.tags.size > it.card.genres.size })
    }

    @Test
    fun theTagsAreThoseOfTheTitlesAndOneIsAdult() {
        assertEquals(sample.media.flatMap { it.tags }.toSet(), sample.tags.map { it.name }.toSet())
        assertEquals(sample.tags.distinctBy { it.name }, sample.tags)
        assertEquals(1, sample.tags.count { it.isAdult })
    }

    @Test
    fun everyDiscoverRowFillsAScreen() {
        val anime = ofType(MediaType.ANIME)
        val manga = ofType(MediaType.MANGA)
        val thisSeason = anime.filter { it.season == Season(MediaSeason.FALL, 2026) }
        val nextSeason = anime.filter { it.season == Season(MediaSeason.WINTER, 2027) }

        for (row in listOf(anime, manga, thisSeason, nextSeason, manga.filter { it.country == "KR" })) {
            assertTrue(row.count { !it.card.isAdult } >= 15, "${row.size} titles don't fill a row")
        }
        assertTrue(anime.count { !it.card.isAdult } > 50, "No Chart has a second page")
    }

    @Test
    fun theEdgeCasesAreThere() {
        val cards = sample.media.map { it.card }

        assertTrue(cards.any { it.isAdult })
        assertTrue(cards.any { (it.title.english?.length ?: 0) > 100 })
        assertTrue(cards.any { it.title.english == null })
        assertTrue(cards.any { it.format == MediaFormat.NOVEL })
        assertTrue(sample.library.any { it.status == MediaListStatus.COMPLETED && it.scoreRaw == 0 })
    }

    @Test
    fun theLibraryHasEveryStatusOfBothTypes() {
        for (type in MediaType.entries) {
            val statuses = entriesOf(type).map { it.status }.toSet()
            assertEquals(MediaListStatus.entries.toSet(), statuses, "$type")
        }
    }

    @Test
    fun theLibraryHasSixtyWatchingAnimeAndTwoCustomLists() {
        val watching = entriesOf(MediaType.ANIME).count { it.status == MediaListStatus.CURRENT }

        assertTrue(watching >= 60, "$watching Watching anime")
        assertEquals(2, sample.viewer.animeCustomLists.size)
        for (list in sample.viewer.animeCustomLists) {
            assertTrue(sample.library.any { list in it.customLists }, "$list is empty")
        }
    }

    @Test
    fun someTitlesAreNotInTheLibrary() {
        val inLibrary = sample.library.map { it.mediaId }

        assertEquals(inLibrary.distinct(), inLibrary)
        for (type in MediaType.entries) {
            assertTrue(ofType(type).any { it.card.id !in inLibrary }, "Every $type is in the Library")
        }
    }

    @Test
    fun progressFitsTheMedia() {
        for (entry in sample.library) {
            val card = cardOf(entry)
            val length = card.episodes ?: card.chapters
            val aired = card.nextAiringEpisode?.let { it.episode - 1 }
            val end = listOfNotNull(length, aired).minOrNull() ?: Int.MAX_VALUE

            assertTrue(entry.progress in 0..end, "${entry.progress} of $end: ${card.title.romaji}")
            if (entry.status == MediaListStatus.COMPLETED) assertEquals(length, entry.progress)
            if (entry.status == MediaListStatus.CURRENT) assertNotEquals(length, entry.progress)
        }
    }

    @Test
    fun someWatchingAnimeAreCaughtUpAndSomeAreBehind() {
        val behind = entriesOf(MediaType.ANIME).filter { it.status == MediaListStatus.CURRENT }
            .mapNotNull { entry -> cardOf(entry).nextAiringEpisode?.let { it.episode - 1 - entry.progress } }

        assertTrue(behind.any { it == 0 })
        assertTrue(behind.any { it > 0 })
    }

    @Test
    fun libraryChangesCountBackFromNow() = everyStart { start, _, sample ->
        val changes = sample.library.map { it.updatedAt }

        assertEquals(changes.sortedDescending(), changes)
        assertTrue(changes.first() in start - 1.days..<start)
        assertTrue(sample.library.all { it.createdAt < it.updatedAt })
    }

    @Test
    fun anAiringAnimeIsWatchedAfterItAired() = everyStart { _, zone, sample ->
        val cards = sample.media.associate { it.card.id to it.card }
        for (entry in sample.library.filter { it.status == MediaListStatus.CURRENT }) {
            val next = cards.getValue(entry.mediaId).nextAiringEpisode ?: continue
            val premiere = next.airingAt - 7.days * (next.episode - 1)
            val watched = next.airingAt - 7.days * (next.episode - entry.progress)

            assertTrue(assertNotNull(entry.startedOn) >= premiere.dateIn(zone), "$entry began before $premiere")
            assertTrue(entry.updatedAt >= watched, "$entry changed before $watched")
        }
    }

    @Test
    fun libraryAnimeAirEarlierAndLaterToday() = everyStart { start, zone, sample ->
        val watched = sample.library.filter { it.status in ShownInAirsToday }.map { it.mediaId }
        val today = sample.airingSchedule
            .filter { it.mediaId in watched && it.episode.airingAt.dateIn(zone) == start.dateIn(zone) }

        assertTrue(today.any { it.episode.airingAt < start }, "Nothing aired yet at $start in $zone")
        assertTrue(today.any { it.episode.airingAt > start }, "Nothing airs later at $start in $zone")
    }

    @Test
    fun theNextEpisodeIsTheFirstComingOneOfTheSchedule() = everyStart { start, _, sample ->
        for (media in sample.media.filter { it.card.type == MediaType.ANIME }) {
            val coming = sample.airingSchedule.map { it.takeIf { airing -> airing.mediaId == media.card.id }?.episode }
                .firstOrNull { it != null && it.airingAt > start }

            assertEquals(coming, media.card.nextAiringEpisode)
            assertEquals(media.card.status == MediaStatus.RELEASING, coming != null)
        }
    }

    @Test
    fun theSeasonIsTheCurrentOne() {
        val seasons = mapOf(
            "2026-01-01" to Season(MediaSeason.WINTER, 2026),
            "2026-03-31" to Season(MediaSeason.WINTER, 2026),
            "2026-04-01" to Season(MediaSeason.SPRING, 2026),
            "2026-07-15" to Season(MediaSeason.SUMMER, 2026),
            "2026-10-01" to Season(MediaSeason.FALL, 2026),
            "2026-12-31" to Season(MediaSeason.FALL, 2026),
        )
        for ((date, season) in seasons) {
            assertEquals(season, currentSeasonAt(Instant.parse("${date}T12:00:00Z"), TimeZone.UTC), date)
        }
    }

    @Test
    fun theSeasonIsReadInTheDevicesTimeZone() {
        val lastEveningOfTheYear = Instant.parse("2026-12-31T18:00:00Z")

        assertEquals(Season(MediaSeason.WINTER, 2027), currentSeasonAt(lastEveningOfTheYear, Tokyo))
    }

    private fun currentSeasonAt(start: Instant, zone: TimeZone): Season =
        SampleData(start, zone).media.filter { it.card.status == MediaStatus.RELEASING }
            .mapNotNull { it.season }.distinct().single()

    private fun ofType(type: MediaType) = sample.media.filter { it.card.type == type }

    private fun cardOf(entry: SampleLibraryEntry) = sample.media.single { it.card.id == entry.mediaId }.card

    private fun entriesOf(type: MediaType) = sample.library.filter { cardOf(it).type == type }

    /** Around noon and close to both ends of a day, in two time zones. */
    private fun everyStart(check: (start: Instant, zone: TimeZone, sample: SampleData) -> Unit) {
        for (zone in listOf(TimeZone.UTC, Tokyo)) {
            for (time in listOf("00:01", "12:00", "14:59", "15:01", "23:59")) {
                val start = Instant.parse("2026-11-18T$time:00Z")
                check(start, zone, SampleData(start, zone))
            }
        }
    }

    private fun Instant.dateIn(zone: TimeZone): LocalDate = toLocalDateTime(zone).date
}

/** The statuses whose anime Home's Airs today shows. */
private val ShownInAirsToday =
    setOf(MediaListStatus.CURRENT, MediaListStatus.REPEATING, MediaListStatus.PLANNING)

/** How many items AniList gives of a list inside a person. */
private const val PAGE = 25

private val Tokyo: TimeZone = FixedOffsetTimeZone(UtcOffset(hours = 9))
