// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.model

// The choices saved in the Viewer's AniList account, under AniList's names. A Guest has none of them.

/** How the Viewer scores: out of 100, out of 10 with one decimal, out of 10, five stars, or three smileys. */
enum class ScoreFormat { POINT_100, POINT_10_DECIMAL, POINT_10, POINT_5, POINT_3 }

/**
 * The language titles are shown in. The app shows a `_STYLISED` value as its plain one, but keeps it apart, so that it
 * never overwrites a value it doesn't offer.
 */
enum class TitleLanguage { ROMAJI, ENGLISH, NATIVE, ROMAJI_STYLISED, ENGLISH_STYLISED, NATIVE_STYLISED }

/** How the names of characters and staff are shown. */
enum class StaffNameLanguage {
    /** The given name first. */
    ROMAJI_WESTERN,

    /** The family name first. */
    ROMAJI,

    NATIVE,
}
