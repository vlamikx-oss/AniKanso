// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.auth.api

import dev.vlamikx.anikanso.core.model.ScoreFormat
import dev.vlamikx.anikanso.core.model.StaffNameLanguage
import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.core.model.ViewerOptionValues

/** Changes what the Viewer chose on AniList. A `data` Layer reads the Viewer options from the database instead. */
interface ViewerOptions {

    /**
     * Saves [option] on AniList, and then on this device, where every screen follows it. It works only online and is never
     * tried again later (ADR-0066). A failure is an `AppError`, and changes nothing here. A change that has begun is
     * finished even when its caller is cancelled, and changes are saved in the order they were asked for.
     */
    suspend fun update(option: ViewerOption): Result<Unit>
}

/** A new value for one of the Viewer options. */
sealed interface ViewerOption {

    data class Titles(val language: TitleLanguage) : ViewerOption

    data class Names(val language: StaffNameLanguage) : ViewerOption

    data class Scores(val format: ScoreFormat) : ViewerOption

    data class AdultContent(val shown: Boolean) : ViewerOption
}

/** These Viewer options once [option] is among them. */
fun ViewerOptionValues.with(option: ViewerOption): ViewerOptionValues = when (option) {
    is ViewerOption.Titles -> copy(titleLanguage = option.language)
    is ViewerOption.Names -> copy(staffNameLanguage = option.language)
    is ViewerOption.Scores -> copy(scoreFormat = option.format)
    is ViewerOption.AdultContent -> copy(displayAdultContent = option.shown)
}
