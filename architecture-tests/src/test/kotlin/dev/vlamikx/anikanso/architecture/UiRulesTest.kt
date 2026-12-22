// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.architecture

import com.lemonappdev.konsist.api.declaration.KoClassDeclaration
import com.lemonappdev.konsist.api.declaration.KoFunctionDeclaration
import com.lemonappdev.konsist.api.declaration.combined.KoClassAndInterfaceAndObjectDeclaration
import java.io.File
import kotlin.test.Test

/**
 * The experimental Compose APIs stay in the design system when the build asks for it (ADR-0014), and side effects
 * have one collector. A Contract's State is immutable (ADR-0077). Icons come from `AppIcons` (ADR-0074).
 */
class UiRulesTest {
    @Test
    fun `only the design system opts in to the experimental Compose APIs, when strict`() {
        // Off unless gradle.properties sets anikanso.strictExperimentalApis=true (ADR-0014).
        if (!System.getProperty("anikanso.strictExperimentalApis").toBoolean()) return
        val inSources = ProjectSources.files
            .filterNot { it.invariantModuleName == "core/designsystem" }
            .flatMap { file ->
                val text = file.text.withoutComments()
                ExperimentalApi.findAll(text).map { match ->
                    AgentRule.UI_01.message(
                        what = "${file.invariantModuleName} uses ${match.value}",
                        where = file.whereAt(match.range.first, text),
                    )
                }.toList()
            }
        // A compiler flag opts a whole module in, so build scripts and convention plugins count too.
        val inBuildScripts = buildScripts().flatMap { file ->
            val text = file.readText().withoutComments()
            ExperimentalApiFlag.findAll(text).map { match ->
                AgentRule.UI_01.message(
                    what = "a compiler flag opts in to ${match.groupValues[1]}",
                    where = ProjectSources.where(file, text.lineAt(match.range.first)),
                )
            }.toList()
        }
        assertNoViolations(inSources + inBuildScripts)
    }

    @Test
    fun `each ViewModel's side effects have exactly one collector, in its Route`() {
        val functions = ProjectSources.main.flatMap { file ->
            file.functions(includeNested = true, includeLocal = false).map { file.invariantModuleName to it }
        }
        val collectors = functions
            .filter { (_, function) -> function.name != "CollectSideEffects" }
            .associate { (module, function) -> (module to function) to function.collectorCount() }
            .filterValues { it > 0 }

        val outsideRoutes = collectors.keys.filterNot { (_, function) ->
            function.name.endsWith(
                "Route",
            )
        }.map { (_, function) ->
            AgentRule.UI_02.message(
                what = "${function.name} collects side effects, but only a ViewModel's XxxRoute may",
                where = function.where,
                fix = "collect them in the ViewModel's XxxRoute with viewModel.sideEffects.CollectSideEffects { … } " +
                    "and pass callbacks down",
            )
        }

        val perViewModel = ProjectSources.main.flatMap { file ->
            file.classes().filter { it.sideEffectType() != null && !it.hasAbstractModifier }.mapNotNull { viewModel ->
                val routeName = viewModel.name.removeSuffix("ViewModel") + "Route"
                val route = functions.firstOrNull { (module, f) ->
                    module == file.invariantModuleName && f.name == routeName
                }
                val count = route?.let { collectors[it] } ?: 0
                val hasNoSideEffects = viewModel.sideEffectType() == "Nothing"
                when {
                    hasNoSideEffects && count > 0 -> AgentRule.UI_02.message(
                        what = "$routeName collects the side effects of ${viewModel.name}, whose side effect type " +
                            "is Nothing",
                        where = route!!.second.where,
                        fix = "delete the CollectSideEffects call; a ViewModel with no side effects has no collector",
                    )

                    hasNoSideEffects -> null

                    route == null -> AgentRule.UI_02.message(
                        what = "${viewModel.name} has side effects but no $routeName collects them",
                        where = viewModel.where,
                        fix = "add $routeName in ${file.invariantModuleName} with one " +
                            "viewModel.sideEffects.CollectSideEffects { … }",
                    )

                    count != 1 -> AgentRule.UI_02.message(
                        what = "$routeName collects the side effects of ${viewModel.name} $count times",
                        where = route.second.where,
                    )

                    else -> null
                }
            }
        }
        assertNoViolations(outsideRoutes + perViewModel)
    }

    @Test
    fun `a Contract's State is Immutable and holds immutable collections`() {
        val types = ProjectSources.main.flatMap { file ->
            (file.classes() + file.interfaces() + file.objects()).map { StateType(file.invariantModuleName, it) }
        }
        val unknown = mutableListOf<String>()
        val states = ProjectSources.main.flatMap { file ->
            file.classes().filterNot { it.hasAbstractModifier }.flatMap { viewModel ->
                val name = viewModel.contractTypeArgument(0)?.substringAfterLast('.') ?: return@flatMap emptyList()
                val named = types.filter { it.name == name }
                if (named.isEmpty()) {
                    unknown += AgentRule.UI_03.message(
                        what = "no type $name, the State of ${viewModel.name}, is declared in the project",
                        where = viewModel.where,
                        fix = "declare the State in the screen's Contract, and name it without an alias",
                    )
                }
                // Another module's State may have the same name.
                named.filter { it.module == file.invariantModuleName }.ifEmpty { named }
            }
        }.distinct()
        val violations = states.flatMap { state ->
            val notAnnotated = AgentRule.UI_03.message(
                what = "the State ${state.name} isn't @Immutable",
                where = state.where,
                fix = "annotate ${state.name} with @Immutable",
            ).takeUnless { state.isImmutable }
            listOfNotNull(notAnnotated) + state.withSubtypes(types).flatMap { type ->
                type.properties.mapNotNull { property ->
                    val collection = property.type?.text?.let(OtherCollection::find) ?: return@mapNotNull null
                    AgentRule.UI_03.message(
                        what = "${type.name}.${property.name}, in the State ${state.name}, is a ${collection.value}",
                        where = property.where,
                    )
                }
            }
        }
        assertNoViolations(unknown + violations)
    }

    @Test
    fun `icons come from AppIcons, never from a Material icon library`() {
        val violations = ProjectSources.files.flatMap { file ->
            file.imports
                .filter { it.name.startsWith("androidx.compose.material.icons.") }
                .map {
                    AgentRule.UI_04.message(what = "${file.invariantModuleName} imports ${it.name}", where = it.where)
                }
        }
        assertNoViolations(violations)
    }
}

/** A class, interface or object of a module that may be a Contract's State or one of its cases. */
private data class StateType(val module: String, private val declaration: KoClassAndInterfaceAndObjectDeclaration) {
    val name = declaration.name
    val where = declaration.where
    val isImmutable = declaration.hasAnnotation { it.name == "Immutable" }
    val properties = declaration.properties(includeNested = false)

    /** This type and every type of its module that extends it, such as the cases of a sealed interface. */
    fun withSubtypes(types: List<StateType>): List<StateType> =
        listOf(this) + types.filter { it.module == module && it.name != name && name in it.declaration.parentNames() }
            .flatMap { it.withSubtypes(types) }
}

private val ExperimentalApiNames = listOf(
    "ExperimentalFoundationStyleApi",
    "ExperimentalMediaQueryApi",
).joinToString("|")

private val ExperimentalApi = Regex("""\b($ExperimentalApiNames)\b""")
private val ExperimentalApiFlag = Regex("""(?:optIn\(|-opt-in=)[^)\n]*\b($ExperimentalApiNames)\b""")

private val CollectorCall = Regex("""\bCollectSideEffects\s*[({]""")

private fun KoFunctionDeclaration.collectorCount(): Int = CollectorCall.findAll(text.withoutComments()).count()

/** Kotlin's own collections and arrays, which Compose can't take as stable. `ImmutableList` and its kind don't match. */
private val OtherCollection = Regex(
    """\b(Mutable|Persistent|SnapshotState|Array|Hash|Linked|LinkedHash|Sorted|Tree|Enum)?""" +
        """(List|Set|Map|Collection|Iterable|Sequence)\b|\bArrayDeque\b|\b\w*Array\b""",
)

private fun KoClassDeclaration.sideEffectType(): String? = contractTypeArgument(2)

/** The name of a type argument of `ContractViewModel<State, Event, SideEffect>`, or null for any other class. */
private fun KoClassDeclaration.contractTypeArgument(index: Int): String? = parents()
    .firstOrNull { it.name.substringBefore('<') == CONTRACT_VIEW_MODEL }
    ?.text
    ?.substringAfter('<', missingDelimiterValue = "")
    ?.substringBeforeLast('>')
    ?.withoutTypeArguments()
    ?.split(',')
    ?.getOrNull(index)
    ?.trim()

/** `Paged<Item, Key>, Event` as `Paged, Event`. */
private fun String.withoutTypeArguments(): String =
    generateSequence(this) { it.replace(InnermostTypeArguments, "") }.zipWithNext().first { (a, b) -> a == b }.first

private val InnermostTypeArguments = Regex("<[^<>]*>")

/**
 * Every module's Gradle script but the design system's, which may opt its own module in, and the convention plugins
 * that configure the modules.
 */
private fun buildScripts(): List<File> = ProjectSources.walk().filter { file ->
    val path = file.relativeTo(ProjectSources.rootDir).invariantSeparatorsPath
    (file.name.endsWith(".gradle.kts") && path != "core/designsystem/build.gradle.kts") ||
        (file.extension == "kt" && path.startsWith("build-logic/convention/src/main/"))
}
