// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.model

// AniList's own values, under AniList's names, so that a mapper matches them one to one.

enum class MediaType { ANIME, MANGA }

enum class MediaFormat { TV, TV_SHORT, MOVIE, SPECIAL, OVA, ONA, MUSIC, MANGA, NOVEL, ONE_SHOT }

/** Whether a media is out yet. A Library entry's status is [MediaListStatus]. */
enum class MediaStatus { FINISHED, RELEASING, NOT_YET_RELEASED, CANCELLED, HIATUS }

/** What an anime or manga is made from. */
enum class MediaSource {
    ORIGINAL,
    MANGA,
    LIGHT_NOVEL,
    VISUAL_NOVEL,
    VIDEO_GAME,
    OTHER,
    NOVEL,
    DOUJINSHI,
    ANIME,
    WEB_NOVEL,
    LIVE_ACTION,
    GAME,
    COMIC,
    MULTIMEDIA_PROJECT,
    PICTURE_BOOK,
}

/**
 * The season an anime starts in, in the order of the year.
 *
 * Its name is in the links to a Season, `/season/{season}/{year}`, so renaming one breaks the links already shared.
 */
enum class MediaSeason { WINTER, SPRING, SUMMER, FALL }

/** The status of a Library entry. */
enum class MediaListStatus { CURRENT, PLANNING, COMPLETED, DROPPED, PAUSED, REPEATING }

/** The order of the Library's status tabs and of every choice of a status, whatever order the Viewer gave the lists on AniList. */
val StatusOrder: List<MediaListStatus> = listOf(
    MediaListStatus.CURRENT,
    MediaListStatus.REPEATING,
    MediaListStatus.PLANNING,
    MediaListStatus.COMPLETED,
    MediaListStatus.PAUSED,
    MediaListStatus.DROPPED,
)

/** Whether a title with this status is being watched or read, for the first time or again. */
val MediaListStatus.isInProgress: Boolean
    get() = this == MediaListStatus.CURRENT || this == MediaListStatus.REPEATING

/** What the Viewer can add to their Favourites. */
enum class FavouriteKind { ANIME, MANGA, CHARACTER, STAFF, STUDIO }

/** How much of a media a character is in. */
enum class CharacterRole { MAIN, SUPPORTING, BACKGROUND }

/** What another media is to the one it is shown with, such as its [PREQUEL], in the order a page lists them. */
enum class MediaRelation {
    SOURCE,
    ADAPTATION,
    PREQUEL,
    SEQUEL,
    PARENT,
    SIDE_STORY,
    SPIN_OFF,
    ALTERNATIVE,
    SUMMARY,
    COMPILATION,
    CONTAINS,
    CHARACTER,
    OTHER,
}
