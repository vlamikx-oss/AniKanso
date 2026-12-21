// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.architecture

import com.lemonappdev.konsist.api.provider.KoParentProvider
import kotlin.test.Test

/** Navigation keys work on every platform. */
class NavigationRulesTest {
    @Test
    fun `every NavKey is registered in its module's SerializersModule`() {
        val classes = ProjectSources.main.flatMap { file -> file.classes().map { file to it } }
        val objects = ProjectSources.main.flatMap { file -> file.objects().map { file to it } }
        val interfaces = ProjectSources.main.flatMap { it.interfaces() }

        // Every type that is a NavKey, through any chain of interfaces and classes: `FooKey : NavKey`,
        // `sealed interface FooKey : NavKey` and its subtypes.
        val parentsByName = (classes.map { it.second } + objects.map { it.second } + interfaces)
            .associate { it.name to (it as KoParentProvider).parentNames() }
        val navKeys = mutableSetOf("NavKey")
        do {
            val found = parentsByName.filter { (name, parents) -> name !in navKeys && parents.any { it in navKeys } }
            navKeys += found.keys
        } while (found.isNotEmpty())

        // Only a concrete key is ever on a back stack, so only it is registered.
        val concreteKeys = classes.filter { (_, it) -> !it.hasAbstractModifier && !it.hasSealedModifier }
            .map { (file, it) -> Triple(file, it.name, it.where) } +
            objects.map { (file, it) -> Triple(file, it.name, it.where) }

        val textByModule = ProjectSources.main.groupBy { it.invariantModuleName }
            .mapValues { (_, files) -> files.joinToString("\n") { it.text.withoutComments() } }
        val violations = concreteKeys
            .filter { (_, name, _) -> name in navKeys && name != "NavKey" }
            .filterNot { (file, name, _) ->
                Regex(
                    """subclass\(\s*${Regex.escape(name)}::class""",
                ).containsMatchIn(textByModule.getValue(file.invariantModuleName))
            }
            .map { (file, name, where) ->
                AgentRule.NAV_01.message(
                    what = "NavKey $name isn't registered, so desktop can't save a back stack holding it",
                    where = where,
                    fix = "add subclass($name::class, $name.serializer()) to the polymorphic(NavKey::class) block " +
                        "of ${file.invariantModuleName}'s SerializersModule",
                )
            }
        assertNoViolations(violations)
    }
}

/** The names of a type's direct supertypes, without type arguments. */
internal fun KoParentProvider.parentNames(): List<String> = parents().map { it.name.substringBefore('<') }
