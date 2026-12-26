// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

plugins {
    id("anikanso.room")
    id("anikanso.metro")
    // What Media details keeps as JSON: tags, studios and links.
    id("anikanso.serialization")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            // `api`, because the bindings take `DispatcherProvider`, and on desktop `AppDirs`.
            api(project(":core:common"))
            // `api`, because the card tables take and give out `MediaCard` and `PersonCard`.
            api(project(":core:model"))
            // `api`, because a snapshot is read and written with the serializer of what it holds.
            api(libs.kotlinx.serialization.core)
            // `api`, because a DAO gives out Paging's `PagingSource` (ADR-0054).
            api(libs.room3.paging)
            implementation(libs.kermit)
            // The columns and the snapshots that hold JSON.
            implementation(libs.kotlinx.serialization.json)
        }
        commonTest.dependencies {
            implementation(project(":core:testing"))
        }
        jvmTest.dependencies {
            implementation(libs.room3.testing)
        }
    }
}
