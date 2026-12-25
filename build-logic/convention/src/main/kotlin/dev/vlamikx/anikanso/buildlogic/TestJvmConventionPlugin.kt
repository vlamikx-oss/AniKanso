// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.buildlogic

import org.gradle.api.Action
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.Task
import org.gradle.api.logging.Logging
import org.gradle.api.provider.Provider
import org.gradle.api.services.BuildService
import org.gradle.api.services.BuildServiceParameters
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.testing.Test
import org.gradle.kotlin.dsl.registerIfAbsent
import org.gradle.kotlin.dsl.withType
import org.gradle.process.CommandLineArgumentProvider
import java.io.File
import java.time.Duration
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * What every test JVM does when it crashes or stands still. Each module's convention plugin applies it.
 *
 * - A crash leaves its report, `hs_err_<task>_<pid>.log`, in the root project's `build/reports/crashes/`, which CI
 *   uploads, or in the folder that `ANIKANSO_CRASH_REPORTS` names. It makes no core dump.
 * - On CI a test task fails after [CI_TEST_LIMIT]. Elsewhere it has no limit: a developer sees that it stands still,
 *   and a busy machine can take longer.
 *
 * `build-logic` can't apply its own plugins, so its build script sets the same for its tests.
 */
class TestJvmConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        val reports = providers.environmentVariable(CRASH_REPORTS_VARIABLE)
            .orElse(isolated.rootProject.projectDirectory.dir(CRASH_REPORTS_DIR).asFile.path)
        val limit = providers.environmentVariable("CI").filter(String::toBoolean).map { CI_TEST_LIMIT }
        // One for each module: plugin classes aren't always shared between modules, and a shared service would be.
        val killer = gradle.sharedServices.registerIfAbsent("testJvmKiller$path", TestJvmKiller::class) {}
        tasks.withType<Test>().configureEach {
            val crashReport = CrashReport(reports, path)
            jvmArgumentProviders += crashReport
            timeout.set(limit)
            usesService(killer)
            doFirst(PrepareTestJvm(crashReport, killer))
        }
    }
}

/**
 * How long a test task may take on CI. The slowest takes under 4 minutes there, and the job has 60 (docs/CI.md).
 * `build-logic/convention/build.gradle.kts` has the same limit for its own tests.
 */
private val CI_TEST_LIMIT = Duration.ofMinutes(10)

/** How long a JVM that was asked to end gets before it is killed. */
private val KILL_GRACE = Duration.ofSeconds(15)

private const val CRASH_REPORTS_VARIABLE = "ANIKANSO_CRASH_REPORTS"
private const val CRASH_REPORTS_DIR = "build/reports/crashes"

/**
 * Where the JVMs of the test task [taskPath] write their crash reports. The folder is no input of the task, so a
 * checkout elsewhere can reuse its result from the build cache.
 */
private class CrashReport(@get:Internal val folder: Provider<String>, @get:Internal val taskPath: String) :
    CommandLineArgumentProvider {
    /** The argument up to the process ID, which tells this task's JVMs from all others. */
    @get:Internal
    val argumentPrefix: String
        get() {
            val name = "hs_err_${taskPath.removePrefix(":").replace(':', '.')}_"
            return "-XX:ErrorFile=${File(folder.get(), name).path}"
        }

    override fun asArguments(): Iterable<String> = listOf("$argumentPrefix%p.log", "-XX:-CreateCoredumpOnCrash")
}

/** Makes the reports' folder, which a JVM doesn't, and has the task's JVMs killed when its timeout can't end them. */
private class PrepareTestJvm(private val crashReport: CrashReport, private val killer: Provider<TestJvmKiller>) :
    Action<Task> {
    override fun execute(task: Task) {
        File(crashReport.folder.get()).mkdirs()
        val timeout = task.timeout.orNull ?: return
        killer.get().killAfter(timeout + KILL_GRACE, task.path, crashReport.argumentPrefix)
    }
}

/**
 * Kills test JVMs that outlive their task's timeout. At the timeout Gradle asks them to end, with SIGTERM, and waits. A
 * JVM that got stuck while it was writing its crash report may never answer, so Gradle would wait until the job's own
 * limit. Where the system doesn't show a process's arguments, as on Windows, it finds none, but Gradle's own request
 * ends any process there.
 */
abstract class TestJvmKiller :
    BuildService<BuildServiceParameters.None>,
    AutoCloseable {
    private val timer = Executors.newSingleThreadScheduledExecutor { task ->
        Thread(task, "test JVM killer").apply { isDaemon = true }
    }

    /** Kills this Gradle's child processes with an argument that starts with [argumentPrefix], once [delay] is over. */
    internal fun killAfter(delay: Duration, taskPath: String, argumentPrefix: String) {
        timer.schedule({ kill(taskPath, argumentPrefix) }, delay.toMillis(), TimeUnit.MILLISECONDS)
    }

    private fun kill(taskPath: String, argumentPrefix: String) {
        ProcessHandle.current().children()
            .filter { process ->
                process.info().arguments().orElse(emptyArray()).any { it.startsWith(argumentPrefix) }
            }
            .forEach { process ->
                logger.error("The test JVM ${process.pid()} of $taskPath didn't end at the task's timeout. Killing it.")
                process.destroyForcibly()
            }
    }

    override fun close() {
        timer.shutdownNow()
    }

    private companion object {
        val logger = Logging.getLogger(TestJvmKiller::class.java)
    }
}
