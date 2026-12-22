// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.model

import kotlin.test.Test
import kotlin.test.assertEquals

class PersonNameTest {

    private data class Case(val name: PersonName, val language: StaffNameLanguage?, val expected: String)

    @Test
    fun theNameFollowsTheStaffNameLanguage() {
        // `full` differs from the parts everywhere, so a pick that reads it fails.
        val all = name(first = "Edward", middle = "von", last = "Hohenheim", native = "エドワード")
        val emptyMiddle = name(first = "Hayao", middle = "", last = "Miyazaki", native = "宮崎駿")
        val noNative = name(first = "Spike", middle = null, last = "Spiegel", native = null)
        val blankNative = name(first = "Spike", middle = null, last = "Spiegel", native = "")
        val firstOnly = name(first = "Guts", middle = null, last = null, native = "ガッツ")
        val nativeOnly = name(first = null, middle = null, last = null, native = "米津玄師")
        val cases = listOf(
            Case(all, StaffNameLanguage.ROMAJI_WESTERN, "Edward von Hohenheim"),
            Case(all, StaffNameLanguage.ROMAJI, "Hohenheim von Edward"),
            Case(all, StaffNameLanguage.NATIVE, "エドワード"),
            // A Guest has no name language.
            Case(all, null, "Edward von Hohenheim"),
            Case(emptyMiddle, StaffNameLanguage.ROMAJI_WESTERN, "Hayao Miyazaki"),
            Case(emptyMiddle, StaffNameLanguage.ROMAJI, "Miyazaki Hayao"),
            Case(emptyMiddle, StaffNameLanguage.NATIVE, "宮崎駿"),
            Case(emptyMiddle, null, "Hayao Miyazaki"),
            // Without a native name, the family name doesn't go first.
            Case(noNative, StaffNameLanguage.ROMAJI, "Spike Spiegel"),
            Case(noNative, StaffNameLanguage.NATIVE, "Spike Spiegel"),
            Case(blankNative, StaffNameLanguage.ROMAJI, "Spike Spiegel"),
            Case(blankNative, StaffNameLanguage.NATIVE, "Spike Spiegel"),
            Case(firstOnly, StaffNameLanguage.ROMAJI_WESTERN, "Guts"),
            Case(firstOnly, StaffNameLanguage.ROMAJI, "Guts"),
            // The native name beats an empty one.
            Case(nativeOnly, StaffNameLanguage.ROMAJI_WESTERN, "米津玄師"),
            Case(nativeOnly, StaffNameLanguage.ROMAJI, "米津玄師"),
            Case(nativeOnly, null, "米津玄師"),
        )

        for (case in cases) assertEquals(case.expected, case.name.shownIn(case.language), "$case")
    }

    @Test
    fun aStudioShowsItsNameInEveryLanguage() {
        val studio = PersonCard(PersonKind.STUDIO, id = 2, name = PersonName(full = "Kyoto Animation"))

        for (language in StaffNameLanguage.entries + null) {
            assertEquals("Kyoto Animation", studio.nameIn(language), "$language")
        }
    }

    @Test
    fun aCharacterCardShowsThePickedName() {
        val character = PersonCard(
            PersonKind.CHARACTER,
            id = 1,
            name = name(first = "Hayao", middle = null, last = "Miyazaki", native = "宮崎駿"),
        )

        assertEquals("Miyazaki Hayao", character.nameIn(StaffNameLanguage.ROMAJI))
    }

    private fun name(first: String?, middle: String?, last: String?, native: String?) =
        PersonName(first = first, middle = middle, last = last, full = "The full name", native = native)
}
