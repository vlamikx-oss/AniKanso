// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

plugins {
    id("anikanso.feature.data")
    id("anikanso.apollo")
    id("anikanso.desktop.keyring")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            // `api`, because the generated provider returns `Session` and `:app:shared` must see it.
            api(project(":features:auth:api"))
            // Reads the claims in the token.
            implementation(libs.kotlinx.serialization.json)
        }
        jvmMain.dependencies {
            // The keyring, and the D-Bus it is reached over (ADR-0069, ADR-0071).
            implementation(appLibs.secret.service)
            implementation(appLibs.dbus.java.core)
            runtimeOnly(appLibs.dbus.java.transport)
        }
    }
}
