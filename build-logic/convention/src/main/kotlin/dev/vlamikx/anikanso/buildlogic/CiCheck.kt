// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.buildlogic

import org.gradle.api.Project

private const val CI_CHECK = "ciCheck"

/**
 * Makes this module's `ciCheck` run [checks]: task names, task providers or tasks. `./gradlew ciCheck` runs it in every
 * module, so it's the one command that tells you whether CI will pass.
 */
internal fun Project.ciCheck(vararg checks: Any) {
    val ciCheck = if (CI_CHECK in tasks.names) {
        tasks.named(CI_CHECK)
    } else {
        tasks.register(CI_CHECK) {
            group = "verification"
            description = "Runs every check CI runs for this module."
        }
    }
    ciCheck.configure { dependsOn(*checks) }
}

/** Whether this build was started to run `ciCheck`, in one module or in all of them. */
internal val Project.runsCiCheck: Boolean
    get() = runsTask(CI_CHECK)

/** Whether this build was started to run the task [name], in one module or in all of them. */
internal fun Project.runsTask(name: String): Boolean =
    gradle.startParameter.taskNames.any { it.substringAfterLast(':') == name }
