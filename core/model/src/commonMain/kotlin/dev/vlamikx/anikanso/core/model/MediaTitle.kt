// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.model

/** A media's titles as AniList has them. [shownIn] picks the one a screen shows. */
data class MediaTitle(val romaji: String?, val english: String?, val native: String?)

/**
 * The title every screen shows for the Viewer's title [language], which is null for a Guest: a Guest reads romaji. A
 * title AniList lacks falls back to romaji. A media with no romaji title shows any it has, and "" when it has none.
 */
fun MediaTitle.shownIn(language: TitleLanguage?): String {
    val preferred = when (language) {
        TitleLanguage.ENGLISH, TitleLanguage.ENGLISH_STYLISED -> english
        TitleLanguage.NATIVE, TitleLanguage.NATIVE_STYLISED -> native
        TitleLanguage.ROMAJI, TitleLanguage.ROMAJI_STYLISED, null -> romaji
    }
    return listOf(preferred, romaji, english, native).firstOrNull { !it.isNullOrBlank() }.orEmpty()
}
