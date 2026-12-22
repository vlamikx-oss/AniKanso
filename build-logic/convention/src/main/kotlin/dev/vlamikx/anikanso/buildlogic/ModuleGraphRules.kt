// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.buildlogic

import com.jraska.module.graph.DependencyGraph
import com.jraska.module.graph.Parse
import com.jraska.module.graph.assertion.GraphAssert
import com.jraska.module.graph.assertion.GraphRulesExtension
import com.jraska.module.graph.assertion.tasks.AssertGraphTask
import org.gradle.api.Action
import org.gradle.api.Project
import org.gradle.api.Task
import org.gradle.api.tasks.VerificationException
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.withType

/**
 * The Layer table (ADR-0058) as module-graph-assert rules: each regex matches `from -X> to` for an edge the rule
 * forbids. The list is ordered from the most specific rule to the most general, and an edge reports only the first it
 * breaks, so a forbidden edge prints one ID.
 */
private val GraphRules: List<Pair<AgentRule, List<String>>> = listOf(
    AgentRule.ARCH_01 to listOf(":features:[^:]+:domain -X> :features:[^:]+:api"),
    AgentRule.ARCH_09 to listOf(
        ".* -X> :(core|features:[^:]+):testing",
        """:features:([^:]+):testing -X> (?!:features:\1:api$|:core:(common|model)$).*""",
    ),
    AgentRule.ARCH_06 to listOf(":core:[^:]+ -X> :(features|app):.*"),
    AgentRule.ARCH_02 to listOf(":features:[^:]+:domain -X> (?!:core:(common|model)$).*"),
    AgentRule.ARCH_03 to listOf(":features:[^:]+:api -X> (?!:core:(navigation|model)$).*"),
    AgentRule.ARCH_04 to listOf(
        """:features:([^:]+):data -X> (?!:features:\1:(domain|api)$|""" +
            """:core:(network|database|datastore|di|common|model|sample)$).*""",
    ),
    AgentRule.ARCH_05 to listOf(
        """:features:([^:]+):presentation -X> (?!:features:\1:domain$|:features:[^:]+:api$|""" +
            """:core:(designsystem|ui|resources|navigation|di|common|model)$).*""",
    ),
    AgentRule.ARCH_07 to listOf(
        ":core:navigation -X> (?!:core:di$).*",
        ":core:designsystem -X> (?!:core:resources$).*",
        ":core:ui -X> (?!:core:(designsystem|resources|common|model)$).*",
        ":core:(network|database) -X> (?!:core:(common|di|model)$).*",
        ":core:datastore -X> (?!:core:(common|di)$).*",
        ":core:sample -X> (?!:core:model$).*",
        ":core:(common|model|di|resources) -X> .*",
    ),
    AgentRule.ARCH_08 to listOf(
        ":app:android -X> (?!:app:shared$|:core:designsystem$).*",
        ":app:desktop -X> (?!:app:shared$|:core:(designsystem|common)$).*",
    ),
)

/** Every rule's regexes, which module-graph-assert is configured with. */
internal fun moduleGraphExpressions(): List<String> = GraphRules.flatMap { it.second }

/**
 * The `[AF-ARCH-…]` messages for the [edges] (`from` to `to` module paths) that break a Layer rule, matched with
 * module-graph-assert's own parser so the two can't disagree.
 */
internal fun moduleGraphViolations(edges: List<Pair<String, String>>): List<String> {
    val matchers = GraphRules.map { (rule, expressions) -> rule to expressions.map(Parse::restrictiveMatcher) }
    return edges.sortedWith(compareBy({ it.first }, { it.second })).mapNotNull { edge ->
        val rule = matchers.firstOrNull { (_, ruleMatchers) -> ruleMatchers.any { it.matches(edge) } }?.first
        rule?.message(
            what = "${edge.first} depends on ${edge.second}",
            where = "${edge.first.removePrefix(":").replace(':', '/')}/build.gradle.kts " +
                "(or a convention plugin it applies)",
        )
    }
}

/**
 * Checks the Layer table in `ciCheck` with module-graph-assert, which reads the KMP source sets' own configurations
 * (spike S9), so a dependency added in any of them counts. Its failures are reworded to `[AF-ARCH-…]` messages.
 */
internal fun Project.configureModuleGraphRules() {
    check(this == rootProject) { "The module graph rules are for the root project only." }
    pluginManager.apply("com.jraska.module.graph.assertion")
    extensions.configure<GraphRulesExtension> {
        configurations = setOf(
            "commonMainApi",
            "commonMainImplementation",
            "androidMainApi",
            "androidMainImplementation",
            "jvmMainApi",
            "jvmMainImplementation",
            // The two app modules aren't KMP modules.
            "api",
            "implementation",
        )
        restricted = moduleGraphExpressions().toTypedArray()
    }
    // The plugin sets each task's assertion when it configures the task, so it's wrapped just before it runs.
    tasks.withType<AssertGraphTask>().configureEach { doFirst(WrapInAgentMessages) }
    ciCheck("assertModuleGraph")
}

private object WrapInAgentMessages : Action<Task> {
    override fun execute(task: Task) {
        val graphTask = task as AssertGraphTask
        if (graphTask.assertion !is AgentGraphAssert) graphTask.assertion = AgentGraphAssert(graphTask.assertion)
    }
}

/** Fails with the `[AF-ARCH-…]` messages first; the plugin's own assertion still runs when they find nothing. */
private class AgentGraphAssert(private val delegate: GraphAssert) : GraphAssert {
    override fun assert(dependencyGraph: DependencyGraph) {
        val violations = moduleGraphViolations(dependencyGraph.dependencyPairs())
        if (violations.isNotEmpty()) throw VerificationException(violations.joinToString(separator = "\n"))
        delegate.assert(dependencyGraph)
    }

    private companion object {
        private const val serialVersionUID = 1L
    }
}
