// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.architecture

import com.lemonappdev.konsist.api.declaration.KoClassDeclaration
import com.lemonappdev.konsist.api.declaration.KoFileDeclaration
import com.lemonappdev.konsist.api.provider.modifier.KoVisibilityModifierProvider
import kotlin.test.Test

/** What each Layer may declare and import. The Layer rules over the module graph are `assertModuleGraph`'s. */
class LayerRulesTest {
    @Test
    fun `a data Layer declares nothing public`() {
        val violations = ProjectSources.main.filter { it.layer == "data" }.flatMap { file ->
            topLevelDeclarations(file)
                .filterNot { it.internalOrPrivate }
                .map { declaration ->
                    AgentRule.ARCH_10.message(
                        what = "${declaration.kind} ${declaration.name} in a data Layer isn't internal",
                        where = declaration.where,
                        fix = "make ${declaration.name} internal; the graph still sees an internal " +
                            "@ContributesBinding, and other modules use the domain's interface",
                    )
                }
        }
        assertNoViolations(violations)
    }

    @Test
    fun `a Dto is declared only in a data Layer`() {
        val violations = ProjectSources.files.filter { it.layer != "data" }.flatMap { file ->
            (file.classes() + file.interfaces() + file.objects())
                .filter { it.name.endsWith("Dto") }
                .map {
                    AgentRule.ARCH_11.message(
                        what = "${it.name} is declared in ${file.invariantModuleName}, not in a Feature's data",
                        where = it.where,
                    )
                }
        }
        assertNoViolations(violations)
    }

    @Test
    fun `a ViewModel is declared only in a Presentation layer`() {
        val violations = ProjectSources.main.filter { it.layer != "presentation" }.flatMap { file ->
            file.classes()
                .filter { it.isViewModel && !it.hasAbstractModifier }
                .map {
                    AgentRule.ARCH_12.message(
                        what = "ViewModel ${it.name} is declared in ${file.invariantModuleName}, " +
                            "not in a Feature's presentation",
                        where = it.where,
                    )
                }
        }
        assertNoViolations(violations)
    }

    @Test
    fun `a domain imports no framework`() {
        val violations = ProjectSources.files.filter { it.layer == "domain" }.flatMap { file ->
            file.imports
                .filter { import -> NotInADomain.any { import.name.startsWith(it) } }
                .map {
                    AgentRule.ARCH_14.message(what = "${file.invariantModuleName} imports ${it.name}", where = it.where)
                }
        }
        assertNoViolations(violations)
    }

    @Test
    fun `only the Composition root reads the system clock and time zone`() {
        val violations = ProjectSources.files.filter { it.invariantModuleName != COMPOSITION_ROOT }.flatMap { file ->
            val text = file.text.withoutComments()
            SystemTime.findAll(text).map { match ->
                AgentRule.ARCH_15.message(
                    what = "${file.invariantModuleName} reads ${match.value}",
                    where = file.whereAt(match.range.first, text),
                )
            }
        }
        assertNoViolations(violations)
    }

    @Test
    fun `Apollo, Ktor and Room are imported only where each belongs`() {
        val violations = ProjectSources.files.flatMap { file ->
            file.imports
                .filter { import ->
                    (!file.maySeeApolloAndRoom && ApolloAndRoom.any { import.name.startsWith(it) }) ||
                        (!file.maySeeKtor && import.name.startsWith(KTOR))
                }
                .map {
                    AgentRule.ARCH_13.message(
                        what = "${file.invariantModuleName} imports ${it.name}",
                        where = it.where,
                    )
                }
        }
        assertNoViolations(violations)
    }

    @Test
    fun `only the data Layer that owns a table uses its write DAO`() {
        val violations = ProjectSources.main.filter { it.invariantModuleName != CORE_DATABASE }.flatMap { file ->
            val text = file.text.withoutComments()
            WriteDao.findAll(text)
                .distinctBy { it.value }
                .filter { match ->
                    WriteDaoOwners[match.value.replaceFirstChar(Char::uppercase)] !=
                        file.invariantModuleName
                }
                .map { match ->
                    AgentRule.ARCH_16.message(
                        what = "${file.invariantModuleName} uses ${match.value}",
                        where = file.whereAt(match.range.first, text),
                    )
                }
        }
        assertNoViolations(violations)
    }

    @Test
    fun `every write DAO has an owner`() {
        val violations = ProjectSources.main.filter { it.invariantModuleName == CORE_DATABASE }.flatMap { file ->
            (file.classes() + file.interfaces())
                .filter { it.name.endsWith("WriteDao") && it.name !in WriteDaoOwners }
                .map { AgentRule.ARCH_16.message(what = "${it.name} has no owner", where = it.where) }
        }
        assertNoViolations(violations)
    }

    @Test
    fun `only the sample files of a data Layer and the Composition root import the Offline sample`() {
        val violations = ProjectSources.files.filterNot { it.maySeeSample }.flatMap { file ->
            file.imports
                .filter { it.name.startsWith(CORE_SAMPLE) }
                .map {
                    AgentRule.ARCH_17.message(
                        what = "${file.sourceSetName} of ${file.invariantModuleName} imports ${it.name}",
                        where = it.where,
                    )
                }
        }
        assertNoViolations(violations)
    }
}

/** A domain is pure Kotlin. Plain libraries such as Paging's common module and kotlinx are fine. */
private val NotInADomain = listOf(
    "androidx.compose.",
    "org.jetbrains.compose.",
    "dev.zacsweers.metro",
    "android.",
    "io.ktor.",
    "com.apollographql.",
    "androidx.room.",
    "androidx.room3.",
)

/** A class that extends AndroidX's `ViewModel` or the template's `ContractViewModel`. */
internal val KoClassDeclaration.isViewModel: Boolean
    get() = parentNames().any { it == "ViewModel" || it == CONTRACT_VIEW_MODEL }

/** The template's ViewModel base, in `core:ui`. */
internal const val CONTRACT_VIEW_MODEL = "ContractViewModel"

private val KoFileDeclaration.maySeeApolloAndRoom: Boolean
    get() = layer == "data" || invariantModuleName.startsWith("core/") || invariantModuleName == COMPOSITION_ROOT

/** Ktor only loads pictures for Coil (ADR-0026), so not even a `data` Layer has a use for it. */
private val KoFileDeclaration.maySeeKtor: Boolean
    get() = invariantModuleName == "core/network" || invariantModuleName == COMPOSITION_ROOT

private const val COMPOSITION_ROOT = "app/shared"

/**
 * A `data` Layer reads the Offline sample only in its `Sample*.kt` files, such as its sample remote data source
 * (ADR-0070). `core:sample` itself may, tests included.
 */
private val KoFileDeclaration.maySeeSample: Boolean
    get() = when {
        invariantModuleName == "core/sample" -> true
        isTest -> false
        layer == "data" -> name.startsWith("Sample")
        else -> invariantModuleName == COMPOSITION_ROOT
    }

private const val CORE_SAMPLE = "dev.vlamikx.anikanso.core.sample."

private const val CORE_DATABASE = "core/database"

/** The module that writes the tables of each write DAO, as `core/database/AGENTS.md` lists them. */
private val WriteDaoOwners = mapOf(
    "ViewerWriteDao" to "features/auth/data",
    "LibraryWriteDao" to "features/library/data",
    "LibraryEditWriteDao" to "features/library/data",
    "AiringScheduleWriteDao" to "features/library/data",
    "StatsWriteDao" to "features/profile/data",
    "FavouriteWriteDao" to "features/profile/data",
    "NotificationWriteDao" to "features/notifications/data",
    "NotificationStateWriteDao" to "features/notifications/data",
)

/** A write DAO's type, or the function of `AppDatabase` that gives it out, which needs no import. */
private val WriteDao = Regex("""\b[A-Za-z]\w*WriteDao\b""")

/** What reads the system's clock or time zone. */
private val SystemTime = Regex(
    """\b(?:Clock\.System|System\.currentTimeMillis|TimeZone\.currentSystemDefault|TimeZoneContext\.System)\b""",
)

private val ApolloAndRoom = listOf("com.apollographql.", "androidx.room.", "androidx.room3.")

private const val KTOR = "io.ktor."

private class TopLevel(val kind: String, val name: String, val internalOrPrivate: Boolean, val where: String)

private fun topLevelDeclarations(file: KoFileDeclaration): List<TopLevel> = buildList {
    file.classes(includeNested = false).forEach { add(TopLevel("class", it.name, it.restricted(), it.where)) }
    file.interfaces(includeNested = false).forEach { add(TopLevel("interface", it.name, it.restricted(), it.where)) }
    file.objects(includeNested = false).forEach { add(TopLevel("object", it.name, it.restricted(), it.where)) }
    file.functions(includeNested = false, includeLocal = false).forEach {
        add(TopLevel("function", it.name, it.restricted(), it.where))
    }
    file.properties(includeNested = false).forEach {
        add(TopLevel("property", it.name, it.restricted(), it.where))
    }
}

private fun KoVisibilityModifierProvider.restricted() = hasInternalModifier || hasPrivateModifier
