// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.buildlogic

import com.mikepenz.aboutlibraries.plugin.AboutLibrariesExtension
import com.mikepenz.aboutlibraries.plugin.AboutLibrariesPlugin
import com.mikepenz.aboutlibraries.plugin.AboutLibrariesTask
import org.gradle.api.DefaultTask
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.plugins.ExtensionAware
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.getByType
import org.gradle.kotlin.dsl.register
import org.gradle.work.DisableCachingByDefault
import org.jetbrains.compose.ComposeExtension
import org.jetbrains.compose.resources.ResourcesExtension

/**
 * Lists the libraries the app ships, each with its licence, for the module that sees them all: the Composition root
 * (ADR-0076).
 *
 * AboutLibraries reads them from what each target runs on, at build time and without the network. The list and the
 * app's own licence become Compose resources of that target, `files/libraries.json` and `files/app-licence.txt`, and
 * are never committed. The texts of the libraries' licences are, in the module's `aboutlibraries/licenses/`, and so are
 * the copyright notices that go into them, in `aboutlibraries/notices.json`. `checkLicences` fails when one
 * is missing (`[AF-BUILD-03]`).
 */
class LicencesConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply(AboutLibrariesPlugin::class.java)
        extensions.configure<AboutLibrariesExtension> {
            offlineMode.set(true)
            collect {
                configPath.set(layout.projectDirectory.dir(CONFIG_FOLDER))
                // Takes a configuration by its whole name, below, where the default adds what the target compiles
                // against: that may hold versions, and libraries, the app doesn't ship.
                all.set(true)
                // A BOM is a list of versions, not a library.
                includePlatform.set(false)
            }
            // One entry for `foundation` and `foundation-android`, under the name the build scripts use.
            library { mergePlatformArtifacts.set(true) }
            export { excludeFields.addAll("Library.description", "Library.scm", "Library.funding") }
        }

        val check = registerCheckLicences()
        val resources = (extensions.getByType<ComposeExtension>() as ExtensionAware)
            .extensions.getByType<ResourcesExtension>()
        for (platform in listOf("android", "jvm")) {
            val suffix = platform.replaceFirstChar(Char::uppercase)
            val definitions = layout.buildDirectory.file("generated/licences/$platform/libraries.json")
            val export = tasks.register<AboutLibrariesTask>("export${suffix}Licences") {
                variant.set("${platform}RuntimeClasspath")
                configureOutputFile(definitions)
                configure()
            }
            val assemble = tasks.register<AssembleLicencesTask>("assemble${suffix}Licences") {
                // `map` keeps the dependency on the task, which `flatMap` would lose: it isn't the file's own producer.
                libraries.set(export.map { definitions.get() })
                notices.set(layout.projectDirectory.file("$CONFIG_FOLDER/$NOTICES_FILE"))
                appLicence.set(isolated.rootProject.projectDirectory.file(APP_LICENCE))
                outputDirectory.set(layout.buildDirectory.dir("generated/licences/$platform/composeResources"))
            }
            resources.customDirectory("${platform}Main", assemble.flatMap { it.outputDirectory })
            check.configure { this.definitions.from(export.map { definitions }) }
        }
    }
}

/** Puts a platform's list of libraries and the app's own licence where Compose resources takes them from. */
@DisableCachingByDefault(because = "It writes two small files.")
abstract class AssembleLicencesTask : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val libraries: RegularFileProperty

    /** The libraries' own copyright notices, which go into their licences. */
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val notices: RegularFileProperty

    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val appLicence: RegularFileProperty

    @get:OutputDirectory
    abstract val outputDirectory: DirectoryProperty

    @TaskAction
    fun assemble() {
        val files = outputDirectory.get().dir("files")
        val list = withNotices(libraries.get().asFile.readText(), copyrightNotices(notices.get().asFile.readText()))
        files.file("libraries.json").asFile.apply { parentFile.mkdirs() }.writeText(list)
        appLicence.get().asFile.copyTo(files.file("app-licence.txt").asFile, overwrite = true)
    }
}

/** AboutLibraries' configuration folder, in the module: its `licenses/` holds one file per licence. */
internal const val CONFIG_FOLDER = "aboutlibraries"

/** The libraries' own copyright notices, in the same folder. */
internal const val NOTICES_FILE = "notices.json"

private const val APP_LICENCE = "LICENSES/GPL-3.0-or-later.txt"
