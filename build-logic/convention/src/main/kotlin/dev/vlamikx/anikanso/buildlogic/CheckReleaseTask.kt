// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.buildlogic

import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.Optional
import org.gradle.api.tasks.TaskAction
import org.gradle.work.DisableCachingByDefault
import java.io.File

/**
 * Fails with `[AF-RELEASE-01…03]` when the release would ship a wrong version or couldn't be signed (ADR-0022,
 * ADR-0020), and with `[AF-RELEASE-07]` when it would be the Offline sample (ADR-0070). It prints every violation it
 * finds, not only the first, so one run lists all the fixes. It declares no outputs, so it runs every time: a keystore
 * can appear, or a tag be added, without any input changing.
 */
@DisableCachingByDefault(because = "It reads a few strings and checks that one file exists.")
abstract class CheckReleaseTask : DefaultTask() {
    @get:Input
    abstract val versionName: Property<String>

    @get:Input
    abstract val versionCode: Property<String>

    /** The tags the release is built from: `RELEASE_TAG`, the pushed tag in GitHub Actions, or the tags of HEAD. */
    @get:Input
    abstract val tags: ListProperty<String>

    /** The signing variables that aren't set. Their values never reach the task, so no password is an input. */
    @get:Input
    abstract val missingSigningVariables: ListProperty<String>

    @get:Input
    @get:Optional
    abstract val storeFile: Property<String>

    @get:Input
    abstract val offlineSample: Property<Boolean>

    @TaskAction
    fun check() {
        val violations = listOfNotNull(
            releaseVersionViolation(versionName.get(), versionCode.get()),
            releaseTagViolation(tags.get(), versionName.get()),
            releaseSigningViolation(
                missingSigningVariables.get(),
                storeFile.orNull,
                storeFile.orNull?.let { File(it).isFile } ?: false,
            ),
            releaseSampleViolation(offlineSample.get()),
        )
        if (violations.isNotEmpty()) throw GradleException(violations.joinToString("\n"))
        logger.lifecycle("Releasing ${versionName.get()} (versionCode ${versionCode.get()}), signed.")
    }
}
