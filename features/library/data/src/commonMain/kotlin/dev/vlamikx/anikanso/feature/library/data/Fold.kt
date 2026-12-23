// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.feature.library.data

/**
 * The [text] as the Library's search compares it: without accents, in lower case, and with every form of a character,
 * such as a full-width letter, turned into the common one. The voicing marks of Japanese stay, because が isn't か.
 */
internal fun fold(text: String): String = text.toCompatibleParts().filterNot { it in Accents }.toComposed().lowercase()

/** Unicode's NFKD: each character in its common form, and its accents as characters of their own after it. */
internal expect fun String.toCompatibleParts(): String

/** Unicode's NFC: each character and its marks as one where there is one, such as か and its voicing mark. */
internal expect fun String.toComposed(): String

/** Unicode's combining diacritical marks. */
private val Accents = '\u0300'..'\u036F'
