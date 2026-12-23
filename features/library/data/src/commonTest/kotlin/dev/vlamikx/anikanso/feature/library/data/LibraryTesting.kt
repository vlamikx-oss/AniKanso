// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.data

import androidx.room3.useReaderConnection
import dev.vlamikx.anikanso.core.database.AppDatabase
import dev.vlamikx.anikanso.core.database.LibraryEntryEntity
import dev.vlamikx.anikanso.core.database.ViewerEntity
import dev.vlamikx.anikanso.core.model.MediaCard
import dev.vlamikx.anikanso.core.model.MediaCover
import dev.vlamikx.anikanso.core.model.MediaFormat
import dev.vlamikx.anikanso.core.model.MediaListStatus
import dev.vlamikx.anikanso.core.model.MediaStatus
import dev.vlamikx.anikanso.core.model.MediaTitle
import dev.vlamikx.anikanso.core.model.MediaType
import dev.vlamikx.anikanso.core.model.ScoreFormat
import dev.vlamikx.anikanso.core.model.StaffNameLanguage
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.core.testing.TestStart
import kotlin.time.Instant

/** The Viewer's entry of the media [mediaId], as AniList gives it. */
internal fun libraryEntry(
    mediaId: Int,
    type: MediaType = MediaType.ANIME,
    updatedAt: Instant = TestStart,
    customLists: Set<String> = emptySet(),
): RemoteLibraryEntry = RemoteLibraryEntry(
    entry = LibraryEntryEntity(
        mediaId = mediaId,
        entryId = ENTRY_IDS + mediaId,
        status = MediaListStatus.CURRENT,
        scoreRaw = 85,
        progress = 3,
        progressVolumes = 0,
        rewatches = 0,
        priority = 0,
        private = false,
        notes = null,
        hiddenFromStatusLists = false,
        advancedScores = mapOf("Story" to 8.5, "Audio" to 0.0),
        startedYear = 2026,
        startedMonth = 1,
        startedDay = null,
        completedYear = null,
        completedMonth = null,
        completedDay = null,
        createdAt = TestStart,
        updatedAt = updatedAt,
    ),
    media = MediaCard(
        id = mediaId,
        type = type,
        format = MediaFormat.TV,
        status = MediaStatus.RELEASING,
        isAdult = false,
        title = MediaTitle(romaji = "Pokémon $mediaId", english = null, native = "ポケモン"),
        cover = MediaCover(medium = "m", large = "l", extraLarge = "xl", color = "#e49335"),
        episodes = 12,
        chapters = null,
        volumes = null,
        startYear = 1997,
        weightedScore = 80,
        genres = listOf("Action", "Drama"),
        nextAiringEpisode = null,
    ),
    synonyms = listOf("Pocket Monsters"),
    customLists = customLists,
)

/** AniList's ids of entries and of media overlap, so the tests keep them apart. */
internal const val ENTRY_IDS = 100_000

/** The first column of what [query] finds, as text: no DAO gives out what the Library's search alone reads yet. */
internal suspend fun AppDatabase.texts(query: String): List<String> = useReaderConnection { connection ->
    connection.usePrepared(query) { statement -> buildList { while (statement.step()) add(statement.getText(0)) } }
}

/** The Viewer [id], whose data is on the device. */
internal fun viewer(id: Int): ViewerEntity = ViewerEntity(
    id = id,
    name = "Viewer $id",
    avatarMedium = null,
    avatarLarge = null,
    bannerImage = null,
    siteUrl = null,
    titleLanguage = TitleLanguage.ROMAJI,
    staffNameLanguage = StaffNameLanguage.ROMAJI,
    displayAdultContent = false,
    scoreFormat = ScoreFormat.POINT_10,
    animeCustomLists = listOf("First", "Second"),
    mangaCustomLists = emptyList(),
    advancedScoringEnabled = false,
    advancedScoringSections = emptyList(),
)

internal fun RemoteLibraryEntry.edited(change: LibraryEntryEntity.() -> LibraryEntryEntity): RemoteLibraryEntry =
    copy(entry = entry.change())
