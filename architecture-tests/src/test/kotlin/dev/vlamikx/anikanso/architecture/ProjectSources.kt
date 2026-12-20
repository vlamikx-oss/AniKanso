// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.architecture

import com.lemonappdev.konsist.api.Konsist
import com.lemonappdev.konsist.api.declaration.KoFileDeclaration
import com.lemonappdev.konsist.api.provider.KoLocationProvider
import com.lemonappdev.konsist.api.provider.KoModuleProvider
import com.lemonappdev.konsist.api.provider.KoPathProvider
import com.lemonappdev.konsist.api.provider.KoSourceSetProvider
import java.io.File

/** The Kotlin files the rules read: every module's, main and test, but not the build logic or these tests. */
internal object ProjectSources {
    private val NotScanned = listOf("/build-logic/", "/architecture-tests/")

    val files: List<KoFileDeclaration> = Konsist.scopeFromProject().files
        .filterNot { file -> NotScanned.any { file.invariantProjectPath.startsWith(it) } }
        .sortedBy { it.invariantProjectPath }

    val main: List<KoFileDeclaration> = files.filterNot { it.isTest }

    /** The root project, for the files Konsist doesn't read, such as manifests and build scripts. */
    val rootDir: File = File(checkNotNull(System.getProperty("anikanso.rootDir")) { "Run through Gradle." })

    /** Every file under the root, outside build output, hidden folders and these tests, in a stable order. */
    fun walk(): List<File> = rootDir.walkTopDown()
        .onEnter { it.name != "build" && !it.name.startsWith(".") && it.name != "architecture-tests" }
        .filter { it.isFile }
        .sortedBy { it.path }
        .toList()

    /** A file from [walk] and a line of it, as `path/from/root:line`. */
    fun where(file: File, line: Int): String = "${file.relativeTo(rootDir).invariantSeparatorsPath}:$line"
}

/** A test source set: `commonTest`, `jvmTest`, `androidHostTest`, `test` … */
internal val KoSourceSetProvider.isTest: Boolean
    get() = sourceSetName.contains("test", ignoreCase = true)

/**
 * The module, as `features/characters/data`, with `/` on every OS. Rules read this, never Konsist's `moduleName`,
 * which has the OS's separator: `features\characters\data` on Windows.
 */
internal val KoModuleProvider.invariantModuleName: String
    get() = moduleName.replace('\\', '/')

/** The path from the root, as `/features/characters/data/src/…`, with `/` on every OS (see [invariantModuleName]). */
internal val KoPathProvider.invariantProjectPath: String
    get() = projectPath.replace('\\', '/')

/** `data` for a file of `features/characters/data`, or null outside a Feature. */
internal val KoModuleProvider.layer: String?
    get() = invariantModuleName.split('/').takeIf { it.size == 3 && it[0] == "features" }?.get(2)

/** Where a declaration is, as `path/from/root.kt:line`. */
internal val <T> T.where: String where T : KoLocationProvider, T : KoPathProvider
    get() = "${invariantProjectPath.removePrefix("/")}:${location.substringBeforeLast(':').substringAfterLast(':')}"

/** Where the character at [offset] of a file's [text] is, as `path/from/root.kt:line`. */
internal fun KoFileDeclaration.whereAt(offset: Int, text: String = this.text): String =
    "${invariantProjectPath.removePrefix("/")}:${text.lineAt(offset)}"

internal fun String.lineAt(offset: Int): Int = 1 + substring(0, offset).count { it == '\n' }

/**
 * The text with its comments blanked out, so a rule doesn't fire on a word in a comment. Offsets and lines stay where
 * they were. Comment markers inside string literals are blanked too, which can only hide a violation, never invent one.
 */
internal fun String.withoutComments(): String = CommentPattern.replace(this) { match ->
    match.value.map { if (it == '\n') '\n' else ' ' }.joinToString("")
}

private val CommentPattern = Regex("""/\*[\s\S]*?\*/|//[^\n]*""")

/** Fails with every message, one per line, so each `[AF-…]` line reaches the build's output. */
internal fun assertNoViolations(violations: List<String>) {
    if (violations.isNotEmpty()) throw AssertionError(violations.joinToString(separator = "\n"))
}
