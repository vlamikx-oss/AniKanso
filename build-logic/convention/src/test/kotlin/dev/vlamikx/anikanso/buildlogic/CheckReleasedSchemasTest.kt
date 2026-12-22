// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.buildlogic

import org.gradle.testkit.runner.GradleRunner
import org.gradle.testkit.runner.TaskOutcome
import org.junit.Rule
import org.junit.rules.TemporaryFolder
import java.io.File
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse

/** `checkReleasedSchemas` in a throwaway git repository, whose `origin` is a second one next to it. */
class CheckReleasedSchemasTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val project get() = File(folder.root, projectName)
    private var projectName = "project"
    private val origin get() = File(folder.root, "origin")

    @Test
    fun `passes before the first release, and a tag that isn't a version is none`() {
        setUp()
        release("vnext")
        schema(1, "changed")

        val result = check().build()

        assertEquals(TaskOutcome.SUCCESS, result.task(":checkReleasedSchemas")?.outcome)
        assertContains(result.output, "No release yet")
    }

    @Test
    fun `passes when a new version's file joins the released ones`() {
        setUp()
        release("v0.1.0")
        schema(2, "two")

        assertEquals(TaskOutcome.SUCCESS, check().build().task(":checkReleasedSchemas")?.outcome)
    }

    @Test
    fun `fails naming the released file that changed and the one that is gone`() {
        setUp()
        schema(2, "two")
        release("v0.1.0")
        schema(1, "changed")
        file("$SCHEMAS/2.json").delete()

        val output = check().buildAndFail().output

        assertContains(
            output,
            "[AF-DB-02] the schema file differs from the one v0.1.0 was released with, at $SCHEMAS/1.json. " +
                "Fix: raise the version",
        )
        assertContains(output, "[AF-DB-02] the schema file v0.1.0 was released with is gone, at $SCHEMAS/2.json.")
        assertContains(output, "Why: docs/adr/0078-")
    }

    @Test
    fun `compares with the newest version, not the newest name`() {
        setUp()
        release("v0.9.0")
        schema(2, "two")
        release("v0.10.0")
        schema(2, "changed")

        assertContains(check().buildAndFail().output, "the one v0.10.0 was released with, at $SCHEMAS/2.json")
    }

    @Test
    fun `fetches the tag into a shallow clone that has none, and leaves the clone without it`() {
        setUp()
        release("v0.1.0")
        schema(1, "changed")
        commit()
        git(project, "push", "--quiet", "origin", "HEAD:main")
        projectName = "clone"
        git(
            folder.root,
            "clone",
            "--quiet",
            "--depth=1",
            "--no-tags",
            "--branch=main",
            origin.gitUrl(),
            projectName,
        )

        assertContains(check().buildAndFail().output, "the one v0.1.0 was released with, at $SCHEMAS/1.json")
        assertEquals("", git(project, "tag"))
    }

    @Test
    fun `doesn't cut off the history of a complete clone`() {
        setUp()
        release("v0.1.0")
        // A release this clone hasn't seen.
        git(project, "tag", "--delete", "v0.1.0")
        git(folder.root, "clone", "--quiet", origin.gitUrl(), "other")
        File(folder.root, "other/$SCHEMAS/2.json").writeText("two")
        commit(File(folder.root, "other"))
        git(File(folder.root, "other"), "tag", "v0.2.0")
        git(File(folder.root, "other"), "push", "--quiet", "origin", "v0.2.0")

        assertContains(check().buildAndFail().output, "the schema file v0.2.0 was released with is gone")
        assertEquals("false", git(project, "rev-parse", "--is-shallow-repository"))
    }

    @Test
    fun `without an answer from origin it reads the local tags, but fails in CI`() {
        setUp()
        release("v0.1.0")
        schema(1, "changed")
        git(project, "remote", "set-url", "origin", File(folder.root, "missing").gitUrl())

        assertContains(check().buildAndFail().output, "the one v0.1.0 was released with, at $SCHEMAS/1.json")
        val inCi = check(ci = true).buildAndFail().output
        assertContains(inCi, "Can't read the release tags of origin")
        assertFalse("[AF-DB-02]" in inCi)
    }

    @Test
    fun `without an origin it reads the local tags`() {
        setUp()
        release("v0.1.0")
        schema(1, "changed")
        git(project, "remote", "remove", "origin")

        assertContains(check(ci = true).buildAndFail().output, "the one v0.1.0 was released with, at $SCHEMAS/1.json")
    }

    private fun setUp() {
        git(folder.root, "init", "--quiet", "--bare", "--initial-branch=main", "origin")
        git(folder.root, "init", "--quiet", "--initial-branch=main", "project")
        git(project, "remote", "add", "origin", origin.gitUrl())
        file(".gitignore").writeText(".gradle/\nbuild/\n")
        file("settings.gradle.kts").writeText("rootProject.name = \"sample\"\n")
        // The Room plugin registers the task the same way, but needs an Android SDK and a Kotlin module.
        file("build.gradle.kts").writeText(
            """
            import dev.vlamikx.anikanso.buildlogic.CheckReleasedSchemasTask
            plugins { id("anikanso.serialization") apply false }
            tasks.register<CheckReleasedSchemasTask>("checkReleasedSchemas") {
                rootDirectory.set(layout.projectDirectory)
                schemas.set(layout.projectDirectory.dir("core/database/schemas"))
                requireOrigin.set(providers.environmentVariable("CI").map { it == "true" }.orElse(false))
            }
            """.trimIndent(),
        )
        schema(1, "one")
    }

    /** With a `file://` URL a clone is fetched, as over a network, and can be shallow. Java writes only one slash. */
    private fun File.gitUrl(): String = "file://${toURI().path}"

    private fun schema(version: Int, text: String) = file("$SCHEMAS/$version.json").writeText(text)

    private fun file(path: String) = File(project, path).apply { parentFile.mkdirs() }

    /** Commits the files, tags the commit [tag] and pushes both. */
    private fun release(tag: String) {
        commit()
        git(project, "tag", tag)
        git(project, "push", "--quiet", "origin", "HEAD:main", tag)
    }

    private fun commit(repository: File = project) {
        git(repository, "add", "--all")
        git(
            repository, "-c", "user.name=test", "-c", "user.email=test@localhost", "-c", "commit.gpgsign=false",
            "commit", "--quiet", "--allow-empty", "--message=commit",
        )
    }

    private fun git(directory: File, vararg arguments: String): String {
        val process = ProcessBuilder("git", *arguments).directory(directory).redirectErrorStream(true).start()
        val output = process.inputStream.bufferedReader().readText().trim()
        check(process.waitFor() == 0) { "git ${arguments.joinToString(" ")} failed: $output" }
        return output
    }

    private fun check(ci: Boolean = false): GradleRunner = GradleRunner.create()
        .withProjectDir(project)
        .withPluginClasspath()
        .withEnvironment(System.getenv() - "CI" + if (ci) mapOf("CI" to "true") else emptyMap())
        .withArguments("checkReleasedSchemas", "--configuration-cache", "--stacktrace")

    private companion object {
        const val SCHEMAS = "core/database/schemas/dev.vlamikx.anikanso.core.database.AppDatabase"
    }
}
