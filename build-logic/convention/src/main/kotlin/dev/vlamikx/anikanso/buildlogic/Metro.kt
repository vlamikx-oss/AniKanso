// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.buildlogic

import dev.zacsweers.metro.gradle.MetroPluginExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure

/** Metro for a module that isn't a Feature Layer, such as the Composition root. The Layer plugins apply it themselves. */
class MetroConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = target.applyMetro()
}

/**
 * Applies Metro and turns on contribution providers.
 *
 * With them, an `internal` class annotated `@ContributesBinding`, `@ContributesIntoSet` or `@ContributesIntoMap`
 * reaches the dependency graph in `:app:shared` through a generated public provider, so the class itself stays
 * `internal` (ADR-0030). Without them the graph doesn't see the class at all: a binding goes missing, and a set or
 * map entry is left out without any error. So every module that uses Metro gets the same setting.
 */
internal fun Project.applyMetro() {
    pluginManager.apply("dev.zacsweers.metro")
    extensions.configure<MetroPluginExtension> {
        generateContributionProviders.set(true)
    }
}
