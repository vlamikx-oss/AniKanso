// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.buildlogic

import com.apollographql.apollo.annotations.ApolloExperimental
import com.apollographql.apollo.ast.GQLDefinition
import com.apollographql.apollo.ast.GQLDocument
import com.apollographql.apollo.ast.GQLField
import com.apollographql.apollo.ast.GQLFragmentDefinition
import com.apollographql.apollo.ast.GQLFragmentSpread
import com.apollographql.apollo.ast.GQLInlineFragment
import com.apollographql.apollo.ast.GQLOperationDefinition
import com.apollographql.apollo.ast.GQLSelection
import com.apollographql.apollo.ast.GraphQLIssue
import com.apollographql.apollo.ast.Issue
import com.apollographql.apollo.ast.SourceLocation
import com.apollographql.apollo.ast.UnusedFragment
import com.apollographql.apollo.ast.introspection.toGQLDocument
import com.apollographql.apollo.ast.introspection.toIntrospectionSchema
import com.apollographql.apollo.ast.parseAsGQLDocument
import com.apollographql.apollo.ast.toSDL
import com.apollographql.apollo.ast.validateAsExecutable
import com.apollographql.apollo.ast.validateAsSchema
import okio.Buffer

/** What a GraphQL server answered to [INTROSPECTION_QUERY]. */
internal sealed interface LiveSchemaAnswer {
    /** The server's schema, in the schema language. */
    data class Schema(val sdl: String) : LiveSchemaAnswer

    /** The server is down, as [reason] says. A later try may succeed. */
    data class NotAnswering(val reason: String) : LiveSchemaAnswer

    /** Too many requests. The server takes the next one in [waitSeconds]. */
    data class RateLimited(val waitSeconds: Long) : LiveSchemaAnswer

    /** An answer that no later try would change, such as a refused query. */
    data class Unreadable(val reason: String) : LiveSchemaAnswer
}

/** Sorts an answer by its HTTP [status], its [body] and its `Retry-After` header. */
@OptIn(ApolloExperimental::class)
internal fun liveSchemaAnswer(status: Int, body: String, retryAfter: String?): LiveSchemaAnswer = when {
    status == TOO_MANY_REQUESTS -> LiveSchemaAnswer.RateLimited(
        // AniList's window is a minute, so a longer wait isn't its own.
        (retryAfter?.toLongOrNull() ?: RATE_LIMIT_WINDOW_SECONDS).coerceIn(0, RATE_LIMIT_WINDOW_SECONDS),
    )

    status >= SERVER_ERROR || body.saysApiIsDisabled -> LiveSchemaAnswer.NotAnswering("HTTP $status")

    status != OK -> LiveSchemaAnswer.Unreadable("HTTP $status")

    else -> runCatching { body.toIntrospectionSchema().toGQLDocument().toSDL() }.fold(
        onSuccess = LiveSchemaAnswer::Schema,
        onFailure = { LiveSchemaAnswer.Unreadable("the answer isn't an introspected schema") },
    )
}

/** AniList's message in an outage starts with "The AniList API has been temporarily disabled". */
private val String.saysApiIsDisabled: Boolean
    get() = length < LONGEST_ERROR && contains("API") && contains("disabled", ignoreCase = true)

private const val OK = 200
private const val TOO_MANY_REQUESTS = 429
private const val SERVER_ERROR = 500
private const val RATE_LIMIT_WINDOW_SECONDS = 60L

/** An error is short. A schema, whose descriptions may hold any word, is hundreds of kilobytes. */
private const val LONGEST_ERROR = 10_000

/**
 * The `[AF-RELEASE-08]` messages for the operations and fragments in [files] that the live schema [sdl] of [service]
 * rejects (ADR-0031).
 *
 * Each module's documents are checked together, with the fragments they spread from other modules, as Apollo compiles
 * them. Only what GraphQL itself forbids counts: a deprecated field still answers.
 */
@OptIn(ApolloExperimental::class)
internal fun liveSchemaViolations(service: String, files: List<GraphQlFile>, sdl: String): List<String> {
    val schema = sdl.parseAsGQLDocument().getOrThrow().validateAsSchema().getOrThrow()
    val modules = files.sortedBy { it.path }
        .groupBy(GraphQlFile::module) { Buffer().writeUtf8(it.text).parseAsGQLDocument(it.path).getOrThrow() }
        .mapValues { (_, documents) -> documents.flatMap { it.definitions } }

    return modules.flatMap { (module, own) ->
        val others = (modules - module).values.flatten().filterIsInstance<GQLFragmentDefinition>()
        val definitions = own + spreadFragments(own, others)
        GQLDocument(definitions, sourceLocation = null).validateAsExecutable(schema).issues
            // Nothing spreads some of a shared module's fragments there.
            .filter { it is GraphQLIssue && it !is UnusedFragment }
            .map { violation(service, it, definitions, module) }
    }.distinct()
}

/** The fragments of [others] that [own] spreads, directly or through each other, and doesn't have itself. */
private fun spreadFragments(
    own: List<GQLDefinition>,
    others: List<GQLFragmentDefinition>,
): Collection<GQLFragmentDefinition> {
    val ownNames = own.filterIsInstance<GQLFragmentDefinition>().map { it.name }.toSet()
    val found = mutableMapOf<String, GQLFragmentDefinition>()
    fun visit(selections: List<GQLSelection>) {
        for (selection in selections) {
            if (selection is GQLFragmentSpread && selection.name !in ownNames && selection.name !in found) {
                // One that doesn't exist is reported as an issue of the spread.
                val fragment = others.find { it.name == selection.name } ?: continue
                found[fragment.name] = fragment
                visit(fragment.selections)
            }
            visit(selection.nestedSelections)
        }
    }
    own.forEach { visit(it.rootSelections) }
    return found.values
}

private fun violation(service: String, issue: Issue, definitions: List<GQLDefinition>, module: String): String {
    val location = issue.sourceLocation
    val definition = definitions.find { location in it.sourceLocation }
    val name = when (definition) {
        is GQLOperationDefinition -> "${definition.operationType} ${definition.name ?: "without a name"}"
        is GQLFragmentDefinition -> "fragment ${definition.name}"
        else -> "a document"
    }
    val path = fieldPath(definition?.rootSelections.orEmpty(), location)
    val field = if (path.isEmpty()) "" else ", field ${path.joinToString(".")}"
    return AgentRule.RELEASE_08.message(
        what = "$service's live schema rejects $name$field: ${issue.message}",
        where = location?.let { "${it.filePath}:${it.line}" } ?: module,
    )
}

/** The names of the fields that lead to [location], the outermost first. */
private fun fieldPath(selections: List<GQLSelection>, location: SourceLocation?): List<String> {
    val selection = selections.find { location in it.sourceLocation } ?: return emptyList()
    return listOfNotNull((selection as? GQLField)?.name) + fieldPath(selection.nestedSelections, location)
}

private operator fun SourceLocation?.contains(other: SourceLocation?): Boolean =
    this != null && other != null && filePath == other.filePath && other.start in start until end

private val GQLDefinition.rootSelections: List<GQLSelection>
    get() = when (this) {
        is GQLOperationDefinition -> selections
        is GQLFragmentDefinition -> selections
        else -> emptyList()
    }

private val GQLSelection.nestedSelections: List<GQLSelection>
    get() = when (this) {
        is GQLField -> selections
        is GQLInlineFragment -> selections
        is GQLFragmentSpread -> emptyList()
    }

/**
 * Asks for what the check needs of a schema. AniList's server is older than `isRepeatable`, `specifiedByURL` and
 * `isOneOf`, and refuses a query that names one.
 */
internal val INTROSPECTION_QUERY = """
    query Introspection {
      __schema {
        queryType { name }
        mutationType { name }
        subscriptionType { name }
        types {
          kind
          name
          description
          fields(includeDeprecated: true) {
            name
            description
            args { ...Input }
            type { ...Type }
            deprecationReason
          }
          inputFields { ...Input }
          interfaces { ...Type }
          enumValues(includeDeprecated: true) { name description deprecationReason }
          possibleTypes { ...Type }
        }
        directives { name description locations args { ...Input } }
      }
    }
    fragment Input on __InputValue { name description type { ...Type } defaultValue }
    fragment Type on __Type {
      kind
      name
      ofType { kind name ofType { kind name ofType { kind name ofType { kind name ofType { kind name } } } } }
    }
""".trimIndent()
