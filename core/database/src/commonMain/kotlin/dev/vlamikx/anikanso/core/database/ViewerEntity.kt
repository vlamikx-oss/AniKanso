// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.database

import androidx.room3.Entity
import androidx.room3.PrimaryKey
import dev.vlamikx.anikanso.core.model.ScoreFormat
import dev.vlamikx.anikanso.core.model.StaffNameLanguage
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.core.model.ViewerOptionValues

/**
 * The Viewer: who they are on AniList, their Viewer options, and how their lists are set up. The table has one row, or
 * none for a Guest. While it has one, the Viewer's data is on the device, whether or not their token still works.
 */
@Entity(tableName = "viewer")
data class ViewerEntity(
    @PrimaryKey val id: Int,
    val name: String,
    val avatarMedium: String?,
    val avatarLarge: String?,
    val bannerImage: String?,
    /** Their page on anilist.co. */
    val siteUrl: String?,
    val titleLanguage: TitleLanguage,
    val staffNameLanguage: StaffNameLanguage,
    val displayAdultContent: Boolean,
    val scoreFormat: ScoreFormat,
    /** The names of the Custom lists, in the Viewer's order. */
    val animeCustomLists: List<String>,
    val mangaCustomLists: List<String>,
    /** Whether an entry has a score for each section, such as "Story", besides its own. */
    val advancedScoringEnabled: Boolean,
    /** The names of the anime list's sections, in the Viewer's order. They are kept while advanced scoring is off. */
    val advancedScoringSections: List<String>,
)

/** The Viewer options in the row. A screen that shows nothing else of the Viewer takes them from [ViewerDao]. */
fun ViewerEntity.optionValues(): ViewerOptionValues = ViewerOptionValues(
    titleLanguage = titleLanguage,
    staffNameLanguage = staffNameLanguage,
    scoreFormat = scoreFormat,
    displayAdultContent = displayAdultContent,
)
