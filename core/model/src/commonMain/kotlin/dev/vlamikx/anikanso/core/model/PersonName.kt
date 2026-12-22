// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.core.model

/**
 * The parts of a character's or staff member's name, as AniList has them. [shownIn] builds the name a screen shows
 * from them, never from [full], whose order AniList chooses. A studio has [full] alone.
 */
data class PersonName(
    val first: String? = null,
    val middle: String? = null,
    val last: String? = null,
    val full: String? = null,
    val native: String? = null,
)

/**
 * The name every screen shows for the Viewer's staff name [language], which is null for a Guest: a Guest reads the
 * western order, given name first. The family name goes first only for a name that has a native form, and a name
 * without one shows the western order too. A name with a native form alone shows that.
 */
fun PersonName.shownIn(language: StaffNameLanguage?): String {
    val nativeName = native?.takeUnless(String::isBlank)
    val westernOrder = joinParts(first, middle, last)
    val shown = when (language) {
        StaffNameLanguage.ROMAJI -> if (nativeName == null) westernOrder else joinParts(last, middle, first)
        StaffNameLanguage.NATIVE -> nativeName ?: westernOrder
        StaffNameLanguage.ROMAJI_WESTERN, null -> westernOrder
    }
    return shown.ifEmpty { nativeName.orEmpty() }
}

/** AniList writes a missing part as null or as "". */
private fun joinParts(vararg parts: String?): String = parts.filterNot { it.isNullOrBlank() }.joinToString(" ")
