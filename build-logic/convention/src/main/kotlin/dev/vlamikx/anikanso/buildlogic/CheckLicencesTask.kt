// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.buildlogic

import groovy.json.JsonSlurper
import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.Project
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.api.tasks.TaskProvider
import org.gradle.kotlin.dsl.register
import org.gradle.work.DisableCachingByDefault

/**
 * Fails with `[AF-BUILD-03]` for every licence of a library the app ships whose text isn't committed, for every
 * library that names no licence, and for every library whose licence asks for a copyright notice that isn't committed
 * (ADR-0076).
 */
@DisableCachingByDefault(because = "It reads two small files and writes a one-line report.")
abstract class CheckLicencesTask : DefaultTask() {
    /** The list of libraries of each platform, as AboutLibraries writes it. */
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val definitions: ConfigurableFileCollection

    /** Where the texts belong, from the root of the repository. */
    @get:Input
    abstract val textsFolder: Property<String>

    /** The libraries' own copyright notices. */
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val notices: RegularFileProperty

    /** Written when the check passes, so Gradle skips it until a list changes. */
    @get:OutputFile
    abstract val report: RegularFileProperty

    @TaskAction
    fun check() {
        val libraries = definitions.files.flatMap { file ->
            // The app always ships libraries, so an empty list means AboutLibraries read nothing.
            shippedLibraries(file.readText()).also {
                check(it.isNotEmpty()) { "checkLicences found no library in $file." }
            }
        }
        val violations = licenceViolations(libraries, textsFolder.get()) +
            noticeViolations(libraries, copyrightNotices(notices.get().asFile.readText()), textsFolder.get())
        if (violations.isNotEmpty()) throw GradleException(violations.joinToString(separator = "\n"))
        report.get().asFile.writeText("The licences of all ${libraries.distinct().size} libraries have a text.\n")
    }
}

/** A library as AboutLibraries lists it: its [id], such as `io.coil-kt.coil3:coil-compose`, and its licences. */
internal data class ShippedLibrary(val id: String, val licences: List<ShippedLicence>)

/** [key] is the licence's SPDX ID, or a hash of its name and address where AboutLibraries doesn't know it. */
internal data class ShippedLicence(
    val key: String,
    val name: String,
    val url: String?,
    val hasText: Boolean,
    /** Whether its text has a place for the library's own copyright notice. */
    val asksForNotice: Boolean = false,
)

/** Reads the [definitions] that AboutLibraries writes. */
internal fun shippedLibraries(definitions: String): List<ShippedLibrary> {
    val root = JsonSlurper().parseText(definitions) as Map<*, *>
    val licences = (root["licenses"] as Map<*, *>).map { (key, value) ->
        val licence = value as Map<*, *>
        ShippedLicence(
            key = key as String,
            name = licence["name"] as String,
            url = licence["url"] as String?,
            hasText = !(licence["content"] as String?).isNullOrBlank(),
            asksForNotice = asksForNotice((licence["content"] as String?).orEmpty()),
        )
    }.associateBy { it.key }
    return (root["libraries"] as List<*>).map { value ->
        val library = value as Map<*, *>
        ShippedLibrary(
            library["uniqueId"] as String,
            (library["licenses"] as List<*>).map {
                // An ID in a `libraries/` file that no licence has: AboutLibraries passes it on as it is.
                val key = it as String
                licences[key] ?: ShippedLicence(key, name = key, url = null, hasText = false)
            },
        )
    }
}

/** The `[AF-BUILD-03]` messages for [libraries], whose licences' texts are in [textsFolder]. */
internal fun licenceViolations(libraries: List<ShippedLibrary>, textsFolder: String): List<String> {
    val withoutText = libraries
        .flatMap { library -> library.licences.filterNot { it.hasText }.map { it to library.id } }
        .groupBy({ (licence, _) -> licence }, { (_, library) -> library })
        .toSortedMap(compareBy { it.key })
        .map { (licence, users) ->
            AgentRule.BUILD_03.message(
                what = "the licence \"${licence.name}\" (${licence.url ?: "no address"}) of " +
                    "${namesOf(users)} has no committed text",
                where = textsFolder,
                fix =
                "check that it's compatible with GPL-3.0-or-later, and drop the library if it isn't; then add its " +
                    "text there as ${licence.key}.json, like the others, with \"hash\": \"${licence.key}\"",
            )
        }
    val withoutLicence = libraries.filter { it.licences.isEmpty() }.map { it.id }.distinct().sorted().map { library ->
        AgentRule.BUILD_03.message(
            what = "the library $library names no licence",
            where = textsFolder,
            fix = "find its licence in its repository; then name it in ${textsFolder.substringBeforeLast('/')}" +
                "/libraries/, in a file with the library's \"uniqueId\" and its \"licenses\"",
        )
    }
    return withoutText + withoutLicence
}

/** The `[AF-BUILD-03]` messages for the [libraries] whose licence asks for a notice that [notices] lacks. */
internal fun noticeViolations(
    libraries: List<ShippedLibrary>,
    notices: Map<String, String?>,
    textsFolder: String,
): List<String> = libraries
    .filter { library -> library.id !in notices && library.licences.any { it.asksForNotice } }
    .map { it.id }.distinct().sorted()
    .map { library ->
        AgentRule.BUILD_03.message(
            what = "the library $library has no copyright notice, which its licence asks for",
            where = "${textsFolder.substringBeforeLast('/')}/$NOTICES_FILE",
            fix =
            "copy the notice from the licence in the library's artifact or repository, never from memory, and add " +
                "it there with its source; when that licence states none, the notice is null",
        )
    }

/** The first few of [libraries]: a widespread licence has over a hundred. */
private fun namesOf(libraries: List<String>): String {
    val names = libraries.distinct().sorted()
    return names.take(NAMED).joinToString() + if (names.size > NAMED) " and ${names.size - NAMED} more" else ""
}

private const val NAMED = 3

/** Registers `checkLicences`, and adds it to `ciCheck`. */
internal fun Project.registerCheckLicences(): TaskProvider<CheckLicencesTask> {
    val check = tasks.register<CheckLicencesTask>("checkLicences") {
        group = "verification"
        description = "Checks that the licence of every library the app ships has a committed text and notice."
        textsFolder.set("${path.trim(':').substringBeforeLast(':').replace(':', '/')}/$CONFIG_FOLDER/licenses")
        notices.set(layout.projectDirectory.file("$CONFIG_FOLDER/$NOTICES_FILE"))
        report.set(layout.buildDirectory.file("reports/checkLicences.txt"))
    }
    ciCheck(check)
    return check
}
