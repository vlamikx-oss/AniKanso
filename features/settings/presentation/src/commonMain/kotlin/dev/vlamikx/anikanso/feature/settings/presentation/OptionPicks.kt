// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.settings.presentation

import dev.vlamikx.anikanso.core.model.TitleLanguage
import dev.vlamikx.anikanso.core.model.ViewerOptionValues
import dev.vlamikx.anikanso.feature.auth.api.ViewerOption
import dev.vlamikx.anikanso.feature.auth.api.with

/** The title language the page ticks for this one. It offers no `_STYLISED` value, which AniList's website may have set. */
internal val TitleLanguage.plain: TitleLanguage
    get() = when (this) {
        TitleLanguage.ROMAJI, TitleLanguage.ROMAJI_STYLISED -> TitleLanguage.ROMAJI
        TitleLanguage.ENGLISH, TitleLanguage.ENGLISH_STYLISED -> TitleLanguage.ENGLISH
        TitleLanguage.NATIVE, TitleLanguage.NATIVE_STYLISED -> TitleLanguage.NATIVE
    }

/**
 * Whether [option] is ticked already, so that picking it changes nothing. It is for a plain title language on top of its
 * `_STYLISED` value too, which is never overwritten that way.
 */
internal fun ViewerOptionValues.shows(option: ViewerOption): Boolean = when (option) {
    is ViewerOption.Titles -> titleLanguage.plain == option.language
    is ViewerOption.Names, is ViewerOption.Scores, is ViewerOption.AdultContent -> with(option) == this
}
