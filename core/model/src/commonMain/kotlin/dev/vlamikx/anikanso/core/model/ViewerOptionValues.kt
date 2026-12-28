// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.model

/**
 * The Viewer options, which every screen follows: how titles, names and the Viewer's scores show, and whether adult
 * content does.
 */
data class ViewerOptionValues(
    val titleLanguage: TitleLanguage,
    val staffNameLanguage: StaffNameLanguage,
    val scoreFormat: ScoreFormat,
    val displayAdultContent: Boolean,
) {
    companion object {
        /**
         * What a Guest sees, and a Viewer before their first Sync. Neither has a score of their own to show, and those of
         * AniList's users are out of 100, as AniList keeps them.
         */
        val Guest = ViewerOptionValues(
            titleLanguage = TitleLanguage.ROMAJI,
            staffNameLanguage = StaffNameLanguage.ROMAJI_WESTERN,
            scoreFormat = ScoreFormat.POINT_100,
            displayAdultContent = false,
        )
    }
}
