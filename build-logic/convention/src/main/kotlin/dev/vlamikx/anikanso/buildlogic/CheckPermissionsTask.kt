// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.buildlogic

import com.android.build.api.artifact.SingleArtifact
import com.android.build.api.variant.ApplicationAndroidComponentsExtension
import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.Project
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.kotlin.dsl.getByType
import org.gradle.kotlin.dsl.register
import org.gradle.work.DisableCachingByDefault
import org.w3c.dom.Element

/**
 * Fails with `[AF-RELEASE-09]` for every permission of the release app that `PRIVACY.md` doesn't name (ADR-0018). It
 * reads the merged manifest, because a library can add a permission too.
 */
@DisableCachingByDefault(because = "It reads two small files and writes a one-line report.")
abstract class CheckPermissionsTask : DefaultTask() {
    /** The release variant's manifest, with every library's merged in. */
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val mergedManifest: RegularFileProperty

    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val privacyPolicy: RegularFileProperty

    /** Written when the check passes, so Gradle skips it until the manifest or the policy changes. */
    @get:OutputFile
    abstract val report: RegularFileProperty

    @TaskAction
    fun check() {
        val permissions = permissionsOfManifest(mergedManifest.get().asFile.readText())
        // The app always needs the network, so finding none means the check read nothing.
        check(permissions.isNotEmpty()) { "checkPermissions found no permission in ${mergedManifest.get().asFile}." }
        val violations = permissionViolations(permissions, privacyPolicy.get().asFile.readText())
        if (violations.isNotEmpty()) throw GradleException(violations.joinToString(separator = "\n"))
        report.get().asFile.writeText("$PRIVACY_POLICY names all ${permissions.size} permissions.\n")
    }
}

/**
 * The names a merged [manifest] asks for, without those in the app's own namespace, such as
 * `<applicationId>.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`: they guard the app and ask for nothing. Asking for a
 * permission from a certain Android version on counts too.
 */
internal fun permissionsOfManifest(manifest: String): List<String> {
    val root = parseManifest(manifest).documentElement
    val own = "${root.getAttribute("package")}."
    return listOf("uses-permission", "uses-permission-sdk-23")
        .flatMap { tag -> root.getElementsByTagName(tag).let { nodes -> List(nodes.length, nodes::item) } }
        .map { (it as Element).getAttributeNS(ANDROID_NAMESPACE, "name") }
        .filterNot { it.startsWith(own) }
        .distinct()
        .sorted()
}

/**
 * The `[AF-RELEASE-09]` messages for the [permissions] that the Permissions section of the [privacyPolicy] doesn't name
 * in backticks: Android's own by the short name, any other in full.
 */
internal fun permissionViolations(permissions: List<String>, privacyPolicy: String): List<String> {
    val section = privacyPolicy.lines()
        .dropWhile { it.trim() != "## Permissions" }
        .drop(1)
        .takeWhile { !it.startsWith("## ") }
        .joinToString(separator = "\n")
    return permissions.map { it.removePrefix("android.permission.") }.filter { "`$it`" !in section }.map { name ->
        AgentRule.RELEASE_09.message(
            what = "the release app's permission $name isn't in the Permissions section",
            where = PRIVACY_POLICY,
            fix = "add a row for `$name` to that section's table, with what the app needs it for; if it needs it " +
                "for nothing, remove the permission in the app's manifest with tools:node=\"remove\"",
        )
    }
}

private const val PRIVACY_POLICY = "PRIVACY.md"

/** Registers `checkPermissions` over the release variant's merged manifest, and adds it to `ciCheck`. */
internal fun Project.registerCheckPermissions() {
    val check = tasks.register<CheckPermissionsTask>("checkPermissions") {
        group = "verification"
        description = "Checks that $PRIVACY_POLICY names every permission of the release app."
        privacyPolicy.set(isolated.rootProject.projectDirectory.file(PRIVACY_POLICY))
        report.set(layout.buildDirectory.file("reports/checkPermissions.txt"))
    }
    val components = extensions.getByType<ApplicationAndroidComponentsExtension>()
    components.onVariants(components.selector().withBuildType("release")) { variant ->
        check.configure { mergedManifest.set(variant.artifacts.get(SingleArtifact.MERGED_MANIFEST)) }
    }
    ciCheck(check)
}
