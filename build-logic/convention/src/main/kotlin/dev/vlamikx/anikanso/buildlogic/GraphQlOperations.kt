// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.buildlogic

import com.apollographql.apollo.ast.GQLField
import com.apollographql.apollo.ast.GQLFragmentDefinition
import com.apollographql.apollo.ast.GQLFragmentSpread
import com.apollographql.apollo.ast.GQLInlineFragment
import com.apollographql.apollo.ast.GQLOperationDefinition
import com.apollographql.apollo.ast.GQLSelection
import com.apollographql.apollo.ast.parseAsGQLDocument
import java.io.File

/** A `.graphql` or `.gql` file: where it is, relative to the root project, and its [text]. */
internal data class GraphQlFile(val path: String, val text: String) {
    /** The module's folder: what comes before `/src/`. */
    val module: String get() = path.substringBefore("/src/")
}

/** The [documents], with their paths relative to [root]. */
internal fun readGraphQlFiles(documents: Iterable<File>, root: File): List<GraphQlFile> =
    documents.map { GraphQlFile(it.relativeTo(root).invariantSeparatorsPath, it.readText()) }

/**
 * The `[AF-NET-01]` messages for the operations in [files] that don't have exactly one top-level field (ADR-0073).
 *
 * It counts fields the way they are written: through the fragments an operation spreads at its root, and each alias
 * as a field of its own. A fragment comes from the operation's own module or else from another one, as Apollo finds
 * `:core:network`'s.
 */
internal fun topLevelFieldViolations(files: List<GraphQlFile>): List<String> {
    val definitions = files.sortedBy { it.path }.flatMap { file ->
        file.text.parseAsGQLDocument().getOrThrow().definitions.map { file to it }
    }
    val fragments = definitions.mapNotNull { (file, definition) ->
        (definition as? GQLFragmentDefinition)?.let { file.module to it }
    }

    fun fieldsOf(selections: List<GQLSelection>, module: String, spread: Set<String>): List<GQLField> =
        selections.flatMap { selection ->
            when (selection) {
                is GQLField -> listOf(selection)

                is GQLInlineFragment -> fieldsOf(selection.selections, module, spread)

                is GQLFragmentSpread -> {
                    val named = fragments.filter { (_, fragment) -> fragment.name == selection.name }
                    val (home, fragment) = named.find { it.first == module } ?: named.firstOrNull()
                        // Apollo reports a fragment that doesn't exist.
                        ?: return@flatMap emptyList()
                    // A fragment that spreads itself is Apollo's to report too.
                    if (fragment.name in spread) return@flatMap emptyList()
                    fieldsOf(fragment.selections, home, spread + fragment.name)
                }
            }
        }

    return definitions.mapNotNull { (file, operation) ->
        if (operation !is GQLOperationDefinition) return@mapNotNull null
        val fields = fieldsOf(operation.selections, file.module, emptySet())
        if (fields.size == 1) return@mapNotNull null
        val names = fields.joinToString { field -> field.alias?.let { "$it: ${field.name}" } ?: field.name }
        AgentRule.NET_01.message(
            what = "${operation.operationType} ${operation.name ?: "without a name"} has ${fields.size} top-level " +
                "fields" + if (fields.isEmpty()) "" else ": $names",
            where = "${file.path}:${operation.sourceLocation?.line ?: 1}",
        )
    }
}
