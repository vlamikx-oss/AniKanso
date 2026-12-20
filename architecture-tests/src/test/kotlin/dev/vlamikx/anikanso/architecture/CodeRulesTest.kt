// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.architecture

import com.lemonappdev.konsist.api.KoModifier
import kotlin.test.Test

/** Use cases, coroutines, the database seam and tests. */
class CodeRulesTest {
    @Test
    fun `a use case is a pure domain class with one operator invoke`() {
        val violations = ProjectSources.main.flatMap { file ->
            file.classes().filter { it.name.endsWith("UseCase") }.flatMap { useCase ->
                val publicFunctions = useCase.functions(includeNested = false, includeLocal = false)
                    .filter { it.hasPublicOrDefaultModifier }
                val frameworkImports = file.imports.filter { import -> Frameworks.any { import.name.startsWith(it) } }
                buildList {
                    if (file.layer != "domain") {
                        add("${useCase.name} is in ${file.invariantModuleName}, not in a Feature's domain")
                    }
                    val onlyInvoke = publicFunctions.singleOrNull()?.let {
                        it.name == "invoke" && it.hasOperatorModifier
                    }
                    if (onlyInvoke != true) {
                        val names = publicFunctions.joinToString { it.name }.ifEmpty { "none" }
                        add("${useCase.name}'s public functions are $names, not one operator fun invoke")
                    }
                    frameworkImports.forEach { add("${useCase.name}'s file imports ${it.name}") }
                }.map { AgentRule.DOMAIN_01.message(what = it, where = useCase.where) }
            }
        }
        assertNoViolations(violations)
    }

    @Test
    fun `suspending code never uses runCatching`() {
        val violations = ProjectSources.files.flatMap { file ->
            val text = file.text.withoutComments()
            val suspendFunctions = file.functions(includeNested = true, includeLocal = true)
                .filter { it.hasSuspendModifier }
                .map { function -> function.name to text.rangeOf(function.text) }
            val coroutineBlocks = CoroutineBuilder.findAll(text).map { match ->
                match.groupValues[1] to (match.range.last..text.closingBrace(match.range.last))
            }
            (
                suspendFunctions.map { (name, range) -> "suspend fun $name" to range } +
                    coroutineBlocks.map { (builder, range) -> "a $builder block" to range }
                )
                .flatMap { (scope, range) ->
                    RunCatching.findAll(text.substring(range.first, range.last + 1)).map { match ->
                        range.first + match.range.first to scope
                    }
                }
                .distinctBy { it.first }
                .map { (offset, scope) ->
                    AgentRule.COROUTINE_01.message(
                        what = "runCatching in $scope captures a CancellationException and breaks cancellation",
                        where = file.whereAt(offset, text),
                    )
                }
        }
        assertNoViolations(violations)
    }

    @Test
    fun `PlatformDatabaseBindings is the database's only actual`() {
        val violations = ProjectSources.files.filter { it.invariantModuleName == "core/database" }.flatMap { file ->
            val actuals =
                file.classes(includeNested = false).filter { it.hasActualModifier }.map { it.name to it.where } +
                    file.objects(includeNested = false).filter {
                        it.hasModifier(KoModifier.ACTUAL) &&
                            it.name != DATABASE_SEAM
                    }
                        .map { it.name to it.where } +
                    file.functions(includeNested = false, includeLocal = false).filter { it.hasActualModifier }
                        .map { it.name to it.where } +
                    file.properties(includeNested = false).filter { it.hasActualModifier }
                        .map { it.name to it.where }
            actuals.map { (name, where) ->
                AgentRule.DB_01.message(what = "actual $name in core:database isn't $DATABASE_SEAM", where = where)
            }
        }
        assertNoViolations(violations)
    }

    @Test
    fun `no test uses a mocking library`() {
        val violations = ProjectSources.files.flatMap { file ->
            file.imports.filter { import -> MockingLibraries.any { import.name.startsWith(it) } }.map {
                AgentRule.TEST_01.message(what = "${file.invariantModuleName} imports ${it.name}", where = it.where)
            }
        }
        assertNoViolations(violations)
    }

    @Test
    fun `no manifest overrides a library's minSdk`() {
        val violations = ProjectSources.walk()
            .filter { it.name == "AndroidManifest.xml" && "/src/" in it.invariantSeparatorsPath }
            .flatMap { manifest ->
                manifest.readLines().withIndex().filter { "overrideLibrary" in it.value }.map { (index, _) ->
                    AgentRule.BUILD_02.message(
                        what = "the manifest uses tools:overrideLibrary, which lets the app call APIs its minSdk lacks",
                        where = ProjectSources.where(manifest, index + 1),
                    )
                }
            }
        assertNoViolations(violations)
    }
}

private const val DATABASE_SEAM = "PlatformDatabaseBindings"

private val Frameworks = listOf(
    "android.",
    "androidx.",
    "org.jetbrains.compose.",
    "dev.zacsweers.metro",
    "io.ktor.",
    "com.apollographql.",
)

private val MockingLibraries = listOf(
    "io.mockk.",
    "org.mockito.",
    "io.mockative.",
    "dev.mokkery.",
    "org.kodein.mock.",
    "org.easymock.",
    "org.jmock.",
)

private val RunCatching = Regex("""\brunCatching\b""")

/** `launch {`, `async(Dispatchers.IO) {`, `scope.launch {` … The group is the builder's name. */
private val CoroutineBuilder = Regex("""\b(launch|async)\s*(?:\([^()]*\))?\s*\{""")

/** Where [part], a declaration's text, sits in this file's text with its comments blanked. */
private fun String.rangeOf(part: String): IntRange {
    val blanked = part.withoutComments()
    val start = indexOf(blanked).takeIf { it >= 0 } ?: return IntRange.EMPTY
    return start until start + blanked.length
}

/** The offset of the brace that closes the one at [open], or the end of the text. */
private fun String.closingBrace(open: Int): Int {
    var depth = 0
    for (index in open until length) {
        when (this[index]) {
            '{' -> depth++
            '}' -> if (--depth == 0) return index
        }
    }
    return length - 1
}
