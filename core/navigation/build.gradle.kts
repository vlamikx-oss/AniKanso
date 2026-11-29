// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

plugins {
    // Compose, for the list-detail scene.
    id("anikanso.kmp.compose")
}

// The tests declare their own serializable navigation keys.
apply(plugin = "org.jetbrains.kotlin.plugin.serialization")

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(libs.navigation3.runtime)
            // `Scene` and `SceneStrategy`, which the list-detail scene implements.
            api(libs.navigation3.ui)
            api(libs.kotlinx.serialization.core)
        }
    }
}
