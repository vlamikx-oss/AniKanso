// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.buildlogic

import org.gradle.api.Action
import org.gradle.api.GradleException
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.Task
import org.gradle.api.file.FileCollection
import org.gradle.api.provider.Provider
import org.gradle.api.tasks.Classpath
import org.gradle.api.tasks.Exec
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.testing.Test
import org.gradle.kotlin.dsl.named
import org.gradle.kotlin.dsl.register
import org.gradle.process.CommandLineArgumentProvider

/** The tests on a real keyring, on a locked one and with none, as `scripts/ci/desktop-keyring.sh` takes them. */
private val KEYRING_TESTS = listOf("SecretServiceKeyringTest", "LockedSecretServiceTest", "MissingSecretServiceTest")

/**
 * `ciDesktopKeyring`, for the module that keeps the token in the desktop's keyring: its tests against gnome-keyring, on a
 * session bus of their own (ADR-0069). They need Linux and a bus, so `jvmTest`, and with it `ciCheck`, leaves them out.
 */
class DesktopKeyringConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        tasks.withType(Test::class.java).matching { it.name == JVM_TEST }.configureEach {
            exclude(KEYRING_TESTS.map { "**/$it.class" })
        }
        // The Kotlin plugin has registered `jvmTest` by then.
        afterEvaluate {
            val jvmTest = tasks.named<Test>(JVM_TEST)
            val workDir = layout.buildDirectory.dir("keyring")
            val testPackage = modulePackage
            tasks.register<Exec>("ciDesktopKeyring") {
                group = "verification"
                description = "Runs the tests of the desktop's keyring against a headless gnome-keyring. Linux only."
                executable = isolated.rootProject.projectDirectory.file("scripts/ci/desktop-keyring.sh")
                    .asFile.absolutePath
                argumentProviders += KeyringTestArguments(
                    workDir = workDir.map { it.asFile.absolutePath },
                    java = jvmTest.flatMap { it.javaLauncher }.map { it.executablePath.asFile.absolutePath },
                    classpath = files(jvmTest.map { it.classpath }),
                    tests = KEYRING_TESTS.map { "$testPackage.$it" },
                )
                // Gradle can't compare the keyring.
                outputs.upToDateWhen { false }
                doFirst(StopOutsideLinux)
            }
        }
    }
}

/** What `desktop-keyring.sh` takes. */
private class KeyringTestArguments(
    @get:Input val workDir: Provider<String>,
    @get:Input val java: Provider<String>,
    @get:Classpath val classpath: FileCollection,
    @get:Input val tests: List<String>,
) : CommandLineArgumentProvider {
    override fun asArguments(): Iterable<String> = listOf(workDir.get(), java.get(), classpath.asPath) + tests
}

private object StopOutsideLinux : Action<Task> {
    override fun execute(task: Task) {
        val system = System.getProperty("os.name")
        if (system != "Linux") {
            throw GradleException(
                "ciDesktopKeyring needs a D-Bus session bus and gnome-keyring, which only Linux has, and this is " +
                    "$system. CI runs it on every pull request; docs/CI.md says how to run it on Linux.",
            )
        }
    }
}
