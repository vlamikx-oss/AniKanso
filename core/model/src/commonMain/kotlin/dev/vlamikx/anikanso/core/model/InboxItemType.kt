// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.model

/**
 * What an item of the Inbox tells, under AniList's own names. AniList has more types, all of them social, and the app
 * never asks for those (ADR-0075).
 */
enum class InboxItemType {
    /** An episode aired. */
    AIRING,

    /** AniList has a new title that belongs to one in the Library. */
    RELATED_MEDIA_ADDITION,

    /** A title in the Library changed in a way that matters to its entry. */
    MEDIA_DATA_CHANGE,

    /** Titles in the Library became one. */
    MEDIA_MERGE,

    /** A title in the Library is gone from AniList. */
    MEDIA_DELETION,

    /** AniList decided on what the Viewer submitted about a media. */
    MEDIA_SUBMISSION_UPDATE,

    /** The same about a staff member. */
    STAFF_SUBMISSION_UPDATE,

    /** The same about a character. */
    CHARACTER_SUBMISSION_UPDATE,
}
