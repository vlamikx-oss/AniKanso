// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.buildlogic

import com.android.build.api.dsl.ApplicationExtension
import org.gradle.api.Project
import org.gradle.api.provider.Provider
import org.gradle.kotlin.dsl.register
import java.util.Properties

internal const val CI_ASSEMBLE = "ciAssemble"
internal const val CI_RELEASE = "ciRelease"

/** The version literals in the root `version.properties` (ADR-0022). */
internal fun Project.versionProperties(): Properties {
    val file = isolated.rootProject.projectDirectory.file(VERSION_PROPERTIES)
    val text = providers.fileContents(file).asText.get()
    return Properties().apply { load(text.reader()) }
}

/**
 * Signs the release build type with the keystore the `SIGNING_*` variables name, when all of them are set. Without
 * them the release stays unsigned, which `checkRelease` rejects; local builds and `assembleRelease` don't need them.
 * Only environment variables are read, so no secret is ever written into `gradle.properties`.
 */
internal fun Project.configureReleaseSigning(android: ApplicationExtension) {
    val values = SIGNING_VARIABLES.map(::signingVariable)
    if (values.any { it == null }) return
    val (storeFile, storePassword, keyAlias, keyPassword) = values.map(::checkNotNull)
    val release = android.signingConfigs.create("release") {
        this.storeFile = file(storeFile)
        this.storePassword = storePassword
        this.keyAlias = keyAlias
        this.keyPassword = keyPassword
    }
    android.buildTypes.getByName("release").signingConfig = release
}

internal fun Project.signingVariable(name: String): String? =
    providers.environmentVariable(name).orNull?.takeIf(String::isNotBlank)

/**
 * Registers `ciAssemble`, which builds the minified release APK, as CI does on every pull request. Without the
 * `SIGNING_*` variables it is unsigned, and it needs no tag.
 */
internal fun Project.registerCiAssemble() {
    tasks.register(CI_ASSEMBLE) {
        group = "build"
        description = "Builds the minified release APK, as CI does on every pull request."
        dependsOn("assembleRelease")
    }
}

/**
 * Registers `checkRelease` and `ciRelease`, which runs it, `checkLiveSchema` and `checkBaselineProfiles`, then builds the
 * signed universal APK, the AAB and the SBOM, and copies them into [ANDROID_RELEASE_FILES_DIR] (`collectReleaseFiles`).
 * When `ciRelease` was asked for, the release build waits for the first two, and R8 for the third, which needs the
 * compiled classes. So a wrong version or a stale profile never gets as far as R8. With
 * `-Panikanso.reproducible=true`, `ciRelease` also builds the APK a second time and compares the two (ADR-0034).
 */
internal fun Project.registerCiRelease(applicationId: String, versionName: String, versionCode: String) {
    val check = tasks.register<CheckReleaseTask>("checkRelease") {
        group = "verification"
        description = "Checks the version, the tag and the signing of a release, and that it isn't the Offline sample."
        this.versionName.set(versionName)
        this.versionCode.set(versionCode)
        tags.set(releaseTags())
        missingSigningVariables.set(SIGNING_VARIABLES.filter { signingVariable(it) == null })
        signingVariable(SIGNING_STORE_FILE)?.let { storeFile.set(file(it).absolutePath) }
        offlineSample.set(this@registerCiRelease.offlineSample)
    }
    val profiles = registerCheckBaselineProfiles()
    val releaseFiles = registerReleaseFiles(applicationId, versionName)
    val ciRelease = tasks.register(CI_RELEASE) {
        group = "build"
        description = "Checks the release, then builds the signed universal APK, the AAB and the SBOM."
        dependsOn(check, LIVE_SCHEMA_CHECK_TASK, profiles, releaseFiles)
    }
    if (reproducibleBuild) {
        val compare = registerCheckReproducibleRelease(signed = SIGNING_VARIABLES.all { signingVariable(it) != null })
        ciRelease.configure { dependsOn(compare) }
    }
    if (runsTask(CI_RELEASE)) {
        tasks.named { it == "preReleaseBuild" }.configureEach { dependsOn(check, LIVE_SCHEMA_CHECK_TASK) }
        tasks.named { it == "minifyReleaseWithR8" }.configureEach { dependsOn(profiles) }
    }
}

/**
 * The tags the release is built from, first found first: `RELEASE_TAG`, the tag a GitHub Actions run was pushed for,
 * or the `v…` tags that point at HEAD. Outside a git checkout there are none.
 */
private fun Project.releaseTags(): Provider<List<String>> {
    val explicit = providers.environmentVariable(RELEASE_TAG_VARIABLE).filter(String::isNotBlank).map { listOf(it) }
    val pushed = providers.environmentVariable("GITHUB_REF_TYPE")
        .filter { it == "tag" }
        .flatMap { providers.environmentVariable("GITHUB_REF_NAME") }
        .map { listOf(it) }
    val ofHead = providers.exec {
        commandLine("git", "tag", "--points-at", "HEAD")
        workingDir = isolated.rootProject.projectDirectory.asFile
        isIgnoreExitValue = true
    }.standardOutput.asText.map { output -> output.lines().map(String::trim).filter { it.startsWith("v") } }
    return explicit.orElse(pushed).orElse(ofHead)
}
