// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

package dev.vlamikx.anikanso.buildlogic

import org.gradle.api.Plugin
import org.gradle.api.Project

/**
 * The kotlinx.serialization compiler plugin, for a module that declares `@Serializable` classes: navigation keys,
 * cached snapshots. The `api` and `data` Layers of a Feature get it from their own plugin; another module applies this
 * one.
 */
class SerializationConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        target.pluginManager.apply("org.jetbrains.kotlin.plugin.serialization")
    }
}
