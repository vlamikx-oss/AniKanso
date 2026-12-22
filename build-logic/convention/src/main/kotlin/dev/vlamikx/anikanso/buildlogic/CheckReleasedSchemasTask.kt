// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.buildlogic

import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.Project
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.TaskAction
import org.gradle.kotlin.dsl.register
import org.gradle.process.ExecOperations
import org.gradle.work.DisableCachingByDefault
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import javax.inject.Inject

/**
 * Fails with `[AF-DB-02]` for every Room schema file that the newest release has and that differs from the release's
 * copy or is gone (ADR-0078). It passes until the first `v*` tag exists.
 *
 * It asks `origin` for the tags and fetches the newest one's files itself, because CI checks out neither. It changes
 * no tag and no branch of the checkout. Without an `origin`, the local tags count. When `origin` doesn't answer they
 * count too, with a warning, unless [requireOrigin] is set. It declares no outputs, so it runs every time: a release
 * can appear without any input changing.
 */
@DisableCachingByDefault(because = "It depends on the tags of the remote repository.")
abstract class CheckReleasedSchemasTask : DefaultTask() {
    /** The root project, which is the root of the git checkout. */
    @get:Internal
    abstract val rootDirectory: DirectoryProperty

    /** Where Room writes a file for each schema version. */
    @get:Internal
    abstract val schemas: DirectoryProperty

    /** Whether to fail when `origin` doesn't answer, as CI has to: it has no tags of its own to fall back on. */
    @get:Input
    abstract val requireOrigin: Property<Boolean>

    @get:Inject
    abstract val execOperations: ExecOperations

    @TaskAction
    fun check() {
        val tag = newestReleaseTag()
        if (tag == null) {
            logger.lifecycle("No release yet, so no schema file is frozen.")
            return
        }
        val folder = schemas.get().asFile.relativeTo(rootDirectory.get().asFile).invariantSeparatorsPath
        // Lines of `<mode> blob <id>\t<path>`.
        val released = git("ls-tree", "-r", "-z", "--full-tree", tag.commit, "--", folder).orThrow()
            .split('\u0000')
            .filter(String::isNotEmpty)
            .associate { it.substringAfter('\t') to it.substringBefore('\t').substringAfterLast(' ') }
        val violations = releasedSchemaViolations(tag.name, released, blobIds(released.keys))
        if (violations.isNotEmpty()) throw GradleException(violations.joinToString(separator = "\n"))
    }

    private class ReleaseTag(val name: String, val commit: String)

    /** The newest release's tag, with its files in the local object store. */
    private fun newestReleaseTag(): ReleaseTag? {
        if (git("config", "--get", "remote.origin.url").exitCode != 0) return newestLocalTag()
        val remote = git("ls-remote", "--tags", "--refs", "origin", "v*")
        if (remote.exitCode != 0) {
            if (requireOrigin.get()) throw GradleException("Can't read the release tags of origin: ${remote.error}")
            logger.warn("Origin doesn't answer, so the schema files are compared with the newest local tag.")
            return newestLocalTag()
        }
        // Lines of `<id>\trefs/tags/<name>`.
        val ids = remote.output.lines().filter { '\t' in it }
            .associate { it.substringAfter("refs/tags/") to it.substringBefore('\t') }
        val name = newestRelease(ids.keys) ?: return null
        val id = ids.getValue(name)
        if (git("cat-file", "-e", "$id^{tree}").exitCode != 0) fetchTag(name)
        return ReleaseTag(name, id)
    }

    private fun newestLocalTag(): ReleaseTag? = git("tag", "--list", "v*").takeIf { it.exitCode == 0 }
        ?.let { newestRelease(it.output.lines()) }
        ?.let { ReleaseTag(it, "refs/tags/$it") }

    private fun fetchTag(name: String) {
        // In a complete clone, `--depth` would cut the history off. CI's is shallow, and needs only the one commit.
        val shallow = git("rev-parse", "--is-shallow-repository").output.trim() == "true"
        val depth = if (shallow) arrayOf("--depth=1") else emptyArray()
        git("fetch", "--quiet", "--no-tags", "--no-write-fetch-head", *depth, "origin", "refs/tags/$name").orThrow()
    }

    /** The id git would give each of the [paths] that exists, with the line endings it would commit. */
    private fun blobIds(paths: Set<String>): Map<String, String> {
        val existing = paths.filter { File(rootDirectory.get().asFile, it).isFile }
        if (existing.isEmpty()) return emptyMap()
        val ids = git("hash-object", "--stdin-paths", input = existing.joinToString("\n", postfix = "\n")).orThrow()
        return existing.zip(ids.lines()).toMap()
    }

    private class GitResult(val command: String, val exitCode: Int, val output: String, val error: String) {
        fun orThrow(): String = if (exitCode == 0) output else throw GradleException("$command failed: $error")
    }

    private fun git(vararg arguments: String, input: String = ""): GitResult {
        val output = ByteArrayOutputStream()
        val error = ByteArrayOutputStream()
        val result = execOperations.exec {
            commandLine("git", *arguments)
            workingDir = rootDirectory.get().asFile
            // A remote that wants a password fails instead of waiting for one.
            environment("GIT_TERMINAL_PROMPT", "0")
            standardInput = ByteArrayInputStream(input.toByteArray())
            standardOutput = output
            errorOutput = error
            isIgnoreExitValue = true
        }
        return GitResult("git ${arguments.first()}", result.exitValue, output.toString(), error.toString().trim())
    }
}

/** The newest of the `vMAJOR.MINOR.PATCH` tags in [tags]. Other tags aren't releases (ADR-0022). */
internal fun newestRelease(tags: Collection<String>): String? = tags
    .mapNotNull { tag -> ReleaseTagPattern.matchEntire(tag)?.let { tag to it.groupValues.drop(1).map(String::toInt) } }
    .maxWithOrNull(compareBy({ it.second[0] }, { it.second[1] }, { it.second[2] }))
    ?.first

private val ReleaseTagPattern = Regex("""v(\d+)\.(\d+)\.(\d+)""")

/**
 * The `[AF-DB-02]` messages for the files of the release [tag] that changed since. [released] and [current] hold the
 * content's id for each path. A file only [current] has is a new version's.
 */
internal fun releasedSchemaViolations(
    tag: String,
    released: Map<String, String>,
    current: Map<String, String>,
): List<String> = released.entries.sortedBy { it.key }.mapNotNull { (path, id) ->
    when (current[path]) {
        id -> null
        null -> AgentRule.DB_02.message("the schema file $tag was released with is gone", path)
        else -> AgentRule.DB_02.message("the schema file differs from the one $tag was released with", path)
    }
}

/** Registers `checkReleasedSchemas` in the module whose `schemas/` folder Room fills, and adds it to `ciCheck`. */
internal fun Project.registerCheckReleasedSchemas() {
    val check = tasks.register<CheckReleasedSchemasTask>("checkReleasedSchemas") {
        group = "verification"
        description = "Checks that the Room schema files of the newest release haven't changed."
        rootDirectory.set(isolated.rootProject.projectDirectory)
        schemas.set(layout.projectDirectory.dir(SCHEMAS_DIR))
        requireOrigin.set(providers.environmentVariable("CI").map { it == "true" }.orElse(false))
        // In a build that also compiles the entities, look at the files that build wrote.
        mustRunAfter(COPY_ROOM_SCHEMAS)
    }
    ciCheck(check)
}
