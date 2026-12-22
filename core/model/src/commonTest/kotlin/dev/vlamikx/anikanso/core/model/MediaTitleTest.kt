// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.model

import kotlin.test.Test
import kotlin.test.assertEquals

class MediaTitleTest {

    private data class Case(val title: MediaTitle, val language: TitleLanguage?, val expected: String)

    @Test
    fun theTitleFollowsTheTitleLanguage() {
        val all = MediaTitle(romaji = "Shingeki no Kyojin", english = "Attack on Titan", native = "進撃の巨人")
        val romajiOnly = MediaTitle(romaji = "Mushishi", english = null, native = null)
        val blanks = MediaTitle(romaji = "Mushishi", english = "", native = " ")
        val cases = listOf(
            Case(all, TitleLanguage.ROMAJI, "Shingeki no Kyojin"),
            Case(all, TitleLanguage.ENGLISH, "Attack on Titan"),
            Case(all, TitleLanguage.NATIVE, "進撃の巨人"),
            Case(all, TitleLanguage.ROMAJI_STYLISED, "Shingeki no Kyojin"),
            Case(all, TitleLanguage.ENGLISH_STYLISED, "Attack on Titan"),
            Case(all, TitleLanguage.NATIVE_STYLISED, "進撃の巨人"),
            // A Guest has no title language.
            Case(all, null, "Shingeki no Kyojin"),
            Case(romajiOnly, TitleLanguage.ENGLISH, "Mushishi"),
            Case(romajiOnly, TitleLanguage.NATIVE, "Mushishi"),
            Case(romajiOnly, TitleLanguage.ENGLISH_STYLISED, "Mushishi"),
            Case(romajiOnly, TitleLanguage.NATIVE_STYLISED, "Mushishi"),
            Case(blanks, TitleLanguage.ENGLISH, "Mushishi"),
            Case(blanks, TitleLanguage.NATIVE, "Mushishi"),
            // AniList lets every title be null. Any title beats none.
            Case(MediaTitle(romaji = null, english = "Attack on Titan", native = "進撃の巨人"), null, "Attack on Titan"),
            Case(MediaTitle(romaji = null, english = null, native = "進撃の巨人"), TitleLanguage.ENGLISH, "進撃の巨人"),
            Case(MediaTitle(romaji = null, english = null, native = null), TitleLanguage.ROMAJI, ""),
        )

        for (case in cases) assertEquals(case.expected, case.title.shownIn(case.language), "$case")
    }
}
