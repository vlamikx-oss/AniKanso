// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.buildlogic

import org.gradle.api.provider.Provider
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.Optional
import org.gradle.process.CommandLineArgumentProvider

/** A JVM's default locale, as its `user.language` and `user.country` system properties give it. */
internal data class JvmLocale(val language: String, val country: String)

/**
 * The JVM locale of a POSIX locale name such as `de_DE.UTF-8`, or null for the C locale or no name. The encoding and
 * the modifier are dropped.
 */
internal fun jvmLocaleOf(name: String): JvmLocale? {
    val base = name.substringBefore('.').substringBefore('@')
    if (base.isEmpty() || base == "C" || base == "POSIX") return null
    return JvmLocale(
        language = base.substringBefore('_'),
        country = base.substringAfter('_', missingDelimiterValue = ""),
    )
}

/** The variables that set the language of messages, the first one set and not empty winning, as POSIX has it. */
internal val MESSAGES_LOCALE_VARIABLES = listOf("LC_ALL", "LC_MESSAGES", "LANG")

/**
 * `-Duser.language` and `-Duser.country` for a JVM started by Gradle, from the shell's [localeName]. Gradle passes
 * these in place of its own. The variable is read when the task runs, so a new `LANG` doesn't throw away the
 * configuration cache.
 */
internal class ShellLocaleArguments(
    @get:Input
    @get:Optional
    val localeName: Provider<String>,
) : CommandLineArgumentProvider {
    override fun asArguments(): Iterable<String> {
        val locale = localeName.orNull?.let(::jvmLocaleOf) ?: return emptyList()
        return listOf("-Duser.language=${locale.language}", "-Duser.country=${locale.country}")
    }
}
