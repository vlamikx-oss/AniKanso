// SPDX-FileCopyrightText: The AniKanso contributors
// SPDX-License-Identifier: GPL-3.0-or-later

// The Offline sample's invented catalogue, Viewer and Library (ADR-0070). Only the sample remote data sources and the
// Composition root read it (`[AF-ARCH-17]`).
plugins {
    id("anikanso.kmp.library")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            // `api`, because the sample is given out in these types.
            api(project(":core:model"))
            api(appLibs.kotlinx.datetime)
        }
    }
}
