// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.buildlogic

/**
 * The locale a `values-…` folder holds, as a BCP 47 tag, or null when it holds the default language or its
 * qualifiers name no locale. `values-de` is `de`, `values-pt-rBR` is `pt-BR` and `values-b+sr+Latn` is `sr-Latn`.
 *
 * The locale is the first qualifier, after the mobile country and network codes, in Android resources and Compose
 * resources alike. So `values-night`, `values-dark` and `values-v31` hold none.
 */
internal fun localeOfValuesFolder(name: String): String? {
    val qualifiers = name.split('-')
    if (qualifiers.first() != "values") return null
    val rest = qualifiers.drop(1).dropWhile { it.matches(MobileCode) }
    val language = rest.firstOrNull() ?: return null
    if (language.startsWith("b+")) return language.removePrefix("b+").replace('+', '-')
    if (!language.matches(Language) || language in NotLanguages) return null
    val region = rest.getOrNull(1)?.takeIf { it.matches(Region) }?.removePrefix("r")
    return if (region == null) language else "$language-$region"
}

/** The folder qualifier of a tag from [localeOfValuesFolder]: `pt-BR` is `pt-rBR`, `sr-Latn` is `b+sr+Latn`. */
internal fun valuesQualifierOf(locale: String): String {
    val parts = locale.split('-')
    return when {
        parts.size == 1 -> locale
        parts.size == 2 && parts[1].matches(RegionCode) -> "${parts[0]}-r${parts[1]}"
        else -> "b+" + parts.joinToString("+")
    }
}

private val MobileCode = Regex("""m(cc|nc)\d+""")
private val Language = Regex("""[a-z]{2,3}""")
private val RegionCode = Regex("""[A-Z]{2}|\d{3}""")
private val Region = Regex("""r([A-Z]{2}|\d{3})""")

// The Android qualifiers that look like a language code but aren't one: the car UI mode.
private val NotLanguages = setOf("car")
