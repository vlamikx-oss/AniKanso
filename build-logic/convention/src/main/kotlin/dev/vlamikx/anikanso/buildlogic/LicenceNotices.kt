// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.buildlogic

import groovy.json.JsonOutput
import groovy.json.JsonSlurper

/**
 * The line of a licence's general text where each library has its own copyright notice, as in MIT's. A text without
 * one, such as Apache-2.0's, asks for no notice in it.
 */
private val NoticeLine = Regex("""^Copyright \(c\) <year>.*$""", RegexOption.MULTILINE)

/** Whether a licence's general [text] has a place for the library's own copyright notice. */
internal fun asksForNotice(text: String): Boolean = NoticeLine.containsMatchIn(text)

/** Reads `notices.json`: the copyright notice of each library by its ID, or `null` when its licence states none. */
internal fun copyrightNotices(json: String): Map<String, String?> = (JsonSlurper().parseText(json) as List<*>)
    .flatMap { value ->
        val entry = value as Map<*, *>
        (entry["libraries"] as List<*>).map { it as String to entry["notice"] as String? }
    }
    .toMap()

/**
 * The [definitions] that AboutLibraries writes, with the library's own notice from [notices] in each licence that asks
 * for one. Such a licence is then the library's alone, so it gets a key of its own.
 */
internal fun withNotices(definitions: String, notices: Map<String, String?>): String {
    val root = (JsonSlurper().parseText(definitions) as Map<*, *>).toMutableMap()
    val general = root["licenses"] as Map<*, *>
    val licences = LinkedHashMap<Any?, Any?>(general)
    root["libraries"] = (root["libraries"] as List<*>).map { value ->
        val library = value as Map<*, *>
        val id = library["uniqueId"] as String
        if (id !in notices) return@map library
        val own = (library["licenses"] as List<*>).map { key ->
            val licence = general[key] as Map<*, *>?
            val text = licence?.get("content") as String?
            if (text == null || !asksForNotice(text)) return@map key
            val ownKey = "$key $id"
            // A lambda, so that a `$` in a notice stays one.
            val ownText = NoticeLine.replace(text) { notices[id] ?: NO_NOTICE }
            licences[ownKey] = licence.orEmpty() + mapOf("content" to ownText, "hash" to ownKey)
            ownKey
        }
        library + ("licenses" to own)
    }
    root["licenses"] = licences
    return JsonOutput.toJson(root)
}

/** In English, as the licence around it. */
internal const val NO_NOTICE = "(The licence that comes with this library names no copyright holder.)"
