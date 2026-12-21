// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.architecture

import com.lemonappdev.konsist.api.declaration.KoClassDeclaration
import com.lemonappdev.konsist.api.declaration.KoFunctionDeclaration
import java.io.File
import kotlin.test.Test

/**
 * The experimental Compose APIs stay in the design system when the build asks for it (ADR-0014), and side effects
 * have one collector.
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
}

private val ExperimentalApiNames = listOf(
    "ExperimentalFoundationStyleApi",
    "ExperimentalMediaQueryApi",
).joinToString("|")

private val ExperimentalApi = Regex("""\b($ExperimentalApiNames)\b""")
private val ExperimentalApiFlag = Regex("""(?:optIn\(|-opt-in=)[^)\n]*\b($ExperimentalApiNames)\b""")

private val CollectorCall = Regex("""\bCollectSideEffects\s*[({]""")

private fun KoFunctionDeclaration.collectorCount(): Int = CollectorCall.findAll(text.withoutComments()).count()

/** The third type argument of `ContractViewModel<State, Event, SideEffect>`, or null for any other class. */
private fun KoClassDeclaration.sideEffectType(): String? = parents()
    .firstOrNull { it.name.substringBefore('<') == CONTRACT_VIEW_MODEL }
    ?.text
    ?.substringAfter('<', missingDelimiterValue = "")
    ?.substringBeforeLast('>')
    ?.split(',')
    ?.getOrNull(2)
    ?.trim()

/**
 * Every module's Gradle script but the design system's, which may opt its own module in, and the convention plugins
 * that configure the modules.
 */
private fun buildScripts(): List<File> = ProjectSources.walk().filter { file ->
    val path = file.relativeTo(ProjectSources.rootDir).invariantSeparatorsPath
    (file.name.endsWith(".gradle.kts") && path != "core/designsystem/build.gradle.kts") ||
        (file.extension == "kt" && path.startsWith("build-logic/convention/src/main/"))
}
