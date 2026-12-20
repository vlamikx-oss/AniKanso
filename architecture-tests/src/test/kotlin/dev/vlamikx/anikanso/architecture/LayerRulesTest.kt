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
    fun `Apollo, Ktor and Room are imported only in data, core and the Composition root`() {
        val violations = ProjectSources.files.filterNot { it.maySeeTheDataStack }.flatMap { file ->
            file.imports
                .filter { import -> DataStackPackages.any { import.name.startsWith(it) } }
                .map {
                    AgentRule.ARCH_13.message(
                        what = "${file.invariantModuleName} imports ${it.name}",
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

private val KoFileDeclaration.maySeeTheDataStack: Boolean
    get() = layer == "data" || invariantModuleName.startsWith("core/") || invariantModuleName == "app/shared"

private val DataStackPackages = listOf("com.apollographql.", "io.ktor.", "androidx.room.", "androidx.room3.")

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
