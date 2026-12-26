// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.buildlogic

import org.gradle.api.Action
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.Task
import org.gradle.api.provider.Provider
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.testing.Test
import org.gradle.kotlin.dsl.withType
import org.gradle.process.CommandLineArgumentProvider
import java.io.File
import java.time.Duration

/**
 * What every test JVM does when it crashes or stands still. Each module's convention plugin applies it.
 *
 * - A crash leaves its report, `hs_err_<task>_<pid>.log`, in the root project's `build/reports/crashes/`, which CI
 *   uploads, or in the folder that `ANIKANSO_CRASH_REPORTS` names. It makes no core dump.
 * - On CI a test task fails after [CI_TEST_LIMIT], even when its JVM is stuck and answers nothing. Elsewhere it has no
 *   limit: a developer sees that it stands still, and a busy machine can take longer.
 *
 * `build-logic` can't apply its own plugins, so its build script sets the same for its tests.
 */
class TestJvmConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        val reports = providers.environmentVariable(CRASH_REPORTS_VARIABLE)
            .orElse(isolated.rootProject.projectDirectory.dir(CRASH_REPORTS_DIR).asFile.path)
        val limit = providers.environmentVariable("CI").filter(String::toBoolean).map { CI_TEST_LIMIT }
        tasks.withType<Test>().configureEach {
            jvmArgumentProviders += CrashReportArguments(reports, path)
            timeout.set(limit)
            doFirst(MakeCrashReportsFolder(reports))
        }
    }
}

/**
 * How long a test task may take on CI. The slowest takes under 4 minutes there, and the job has 60 (docs/CI.md).
 * `build-logic/convention/build.gradle.kts` has the same limit for its own tests.
 */
private val CI_TEST_LIMIT = Duration.ofMinutes(10)

private const val CRASH_REPORTS_VARIABLE = "ANIKANSO_CRASH_REPORTS"
private const val CRASH_REPORTS_DIR = "build/reports/crashes"

/**
 * Where the JVMs of the test task [taskPath] write their crash reports. The folder is no input of the task, so a
 * checkout elsewhere can reuse its result from the build cache.
 */
private class CrashReportArguments(@get:Internal val folder: Provider<String>, @get:Internal val taskPath: String) :
    CommandLineArgumentProvider {
    override fun asArguments(): Iterable<String> {
        val task = taskPath.removePrefix(":").replace(':', '.')
        return listOf("-XX:ErrorFile=${File(folder.get(), "hs_err_${task}_%p.log")}", "-XX:-CreateCoredumpOnCrash")
    }
}

/** A JVM doesn't make the folder of its report. */
private class MakeCrashReportsFolder(private val folder: Provider<String>) : Action<Task> {
    override fun execute(task: Task) {
        File(folder.get()).mkdirs()
    }
}
